package com.greenhouse.service.impl;
import com.greenhouse.service.ThresholdRuleService;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.greenhouse.common.result.Result;
import com.greenhouse.dto.request.ThresholdRuleSaveRequest;
import com.greenhouse.dto.response.ThresholdRuleResponse;
import com.greenhouse.entity.LimitRule;
import com.greenhouse.mapper.LimitRulesMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.util.CollectionUtils;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;
import com.alibaba.fastjson2.JSONObject;
import com.greenhouse.entity.Warning;
import com.greenhouse.mapper.WarningMapper;
import com.greenhouse.service.WebSocketPushService;
import java.time.LocalDateTime;

@Service
public class ThresholdRuleServiceImpl implements ThresholdRuleService {

    @Autowired
    private WebSocketPushService webSocketPushService;

    @Autowired
    private LimitRulesMapper limitRulesMapper;

    @Autowired
    private WarningMapper warningMapper;

    // 告警防抖：同一 greenhouse+indicator 在冷却窗口内只推送一次，避免高频上报打爆 DB 与前端
    private final ConcurrentHashMap<String, Long> lastAlarmAt = new ConcurrentHashMap<>();
    private static final long ALARM_COOLDOWN_MS = 60_000;

    @Override
    public Result<ThresholdRuleResponse> saveOrUpdateThreshold(ThresholdRuleSaveRequest request) {
        if (request.getMinValue() != null && request.getMaxValue() != null
                && request.getMinValue() > request.getMaxValue()) {
            return Result.error(500, "error: 阈值设置无效，最小值不能大于最大值");
        }

        LimitRule rule = new LimitRule();
        rule.setGreenhouseId(request.getGreenhouseId());
        rule.setIndicator(request.getIndicator());
        rule.setMinValue(request.getMinValue());
        rule.setMaxValue(request.getMaxValue());
        rule.setEnable(request.getEnable());
        rule.setUpdateTime(LocalDateTime.now());

        String currentRuleId = request.getRuleId();
        if (!StringUtils.hasText(currentRuleId)) {
            currentRuleId = "rule_" + request.getIndicator().toLowerCase() + "_"
                    + UUID.randomUUID().toString().substring(0, 8);
            rule.setRuleId(currentRuleId);
            limitRulesMapper.insert(rule);
        } else {
            rule.setRuleId(currentRuleId);
            limitRulesMapper.updateById(rule);
        }

        ThresholdRuleResponse responseData = new ThresholdRuleResponse();
        responseData.setRuleId(currentRuleId);
        responseData.setGreenhouseId(request.getGreenhouseId());
        responseData.setIndicator(request.getIndicator());
        responseData.setMinValue(request.getMinValue());
        responseData.setMaxValue(request.getMaxValue());
        responseData.setEnable(request.getEnable());
        responseData.setUpdateTime(rule.getUpdateTime().atZone(ZoneId.systemDefault()).toString());

        return Result.success("规则保存成功", responseData);
    }

    /**
     * 按 greenhouseId + indicator 分组，仅保留 updateTime 最新的一条规则。
     */
    @Override
    public List<LimitRule> listThresholdRules(String greenhouseId) {
        LambdaQueryWrapper<LimitRule> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(StringUtils.hasText(greenhouseId), LimitRule::getGreenhouseId, greenhouseId)
                .orderByDesc(LimitRule::getUpdateTime);

        List<LimitRule> ruleList = limitRulesMapper.selectList(queryWrapper);
        if (CollectionUtils.isEmpty(ruleList)) {
            return Collections.emptyList();
        }

        Map<String, List<LimitRule>> groupedRuleMap = ruleList.stream()
                .filter(Objects::nonNull)
                .collect(Collectors.groupingBy(
                        rule -> buildGroupKey(rule.getGreenhouseId(), rule.getIndicator()),
                        LinkedHashMap::new,
                        Collectors.toList()
                ));

        return groupedRuleMap.values().stream()
                .map(this::pickLatestRule)
                .filter(Objects::nonNull)
                .sorted((left, right) -> compareUpdateTimeDesc(left.getUpdateTime(), right.getUpdateTime()))
                .collect(Collectors.toList());
    }

    /**
     * 根据 ruleId 删除规则。
     */
    @Override
    public boolean deleteThresholdRule(String ruleId) {
        if (!StringUtils.hasText(ruleId)) {
            throw new IllegalArgumentException("ruleId不能为空");
        }

        LambdaQueryWrapper<LimitRule> deleteWrapper = new LambdaQueryWrapper<>();
        deleteWrapper.eq(LimitRule::getRuleId, ruleId);
        return limitRulesMapper.delete(deleteWrapper) > 0;
    }

    private String buildGroupKey(String greenhouseId, String indicator) {
        String greenhouseKey = greenhouseId == null ? "" : greenhouseId;
        String indicatorKey = indicator == null ? "" : indicator;
        return greenhouseKey + "#" + indicatorKey;
    }

    private LimitRule pickLatestRule(List<LimitRule> groupedRules) {
        LimitRule latestRule = null;
        for (LimitRule rule : groupedRules) {
            if (rule == null) {
                continue;
            }
            if (latestRule == null) {
                latestRule = rule;
                continue;
            }
            if (compareUpdateTimeDesc(rule.getUpdateTime(), latestRule.getUpdateTime()) < 0) {
                latestRule = rule;
            }
        }
        return latestRule;
    }

    private int compareUpdateTimeDesc(LocalDateTime left, LocalDateTime right) {
        if (left == null && right == null) {
            return 0;
        }
        if (left == null) {
            return 1;
        }
        if (right == null) {
            return -1;
        }
        return right.compareTo(left);
    }

    @Override
    public void checkAndPushAlarm(String greenhouseId, JSONObject sensorData) {
        // 调用你写好的方法：获取该大棚所有启用的最新阈值规则
        List<LimitRule> rules = listThresholdRules(greenhouseId);

        for (LimitRule rule : rules) {
            // 如果规则未启用，直接跳过
            if (rule.getEnable() == null || !rule.getEnable()) continue;

            String indicator = rule.getIndicator();
            // 如果当前传感器没传这个指标，跳过
            if (!sensorData.containsKey(indicator)) continue;

            double actualValue = sensorData.getDoubleValue(indicator);
            boolean isAlarm = false;
            StringBuilder reason = new StringBuilder();

            // 检查是否超出上限
            if (rule.getMaxValue() != null && actualValue > rule.getMaxValue()) {
                isAlarm = true;
                reason.append("高于上限 ").append(rule.getMaxValue());
            }
            // 检查是否低于下限
            else if (rule.getMinValue() != null && actualValue < rule.getMinValue()) {
                isAlarm = true;
                reason.append("低于下限 ").append(rule.getMinValue());
            }

            // 如果触发了告警，推 WebSocket + 写数据库
            if (isAlarm) {
                // 冷却期内不重复告警（同一 greenhouse+indicator）
                String alarmKey = greenhouseId + "#" + indicator;
                long now = System.currentTimeMillis();
                Long last = lastAlarmAt.get(alarmKey);
                if (last != null && now - last < ALARM_COOLDOWN_MS) {
                    continue;
                }
                lastAlarmAt.put(alarmKey, now);

                String warningMsg = String.format("【阈值告警】大棚 %s 的 %s 数据异常！当前值: %s (%s)",
                        greenhouseId, indicator, actualValue, reason.toString());
                webSocketPushService.pushWarning(greenhouseId, warningMsg);
                // 持久化告警记录
                Warning warning = new Warning();
                warning.setDeviceName(greenhouseId);
                warning.setContent(warningMsg);
                warning.setTime(LocalDateTime.now());
                warning.setStatus("active");
                warningMapper.insert(warning);
            }
        }
    }
}
