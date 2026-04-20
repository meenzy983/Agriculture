package com.greenhouse.modules.threshold.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.greenhouse.modules.threshold.entity.ThresholdRule;
import com.greenhouse.modules.threshold.mapper.ThresholdRuleMapper;
import com.greenhouse.modules.threshold.service.ThresholdRuleService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.util.CollectionUtils;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 阈值告警规则 Service 实现。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ThresholdRuleServiceImpl implements ThresholdRuleService {

    private final ThresholdRuleMapper thresholdRuleMapper;

    @Override
    public List<ThresholdRule> listRules(String greenhouseId) {
        LambdaQueryWrapper<ThresholdRule> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(StringUtils.hasText(greenhouseId), ThresholdRule::getGreenhouseId, greenhouseId)
                .orderByDesc(ThresholdRule::getUpdateTime);

        List<ThresholdRule> ruleList = thresholdRuleMapper.selectList(queryWrapper);
        if (CollectionUtils.isEmpty(ruleList)) {
            return Collections.emptyList();
        }

        Map<String, ThresholdRule> latestRuleMap = ruleList.stream()
                .filter(Objects::nonNull)
                .collect(Collectors.toMap(
                        rule -> buildRuleGroupKey(rule.getGreenhouseId(), rule.getIndicator()),
                        Function.identity(),
                        this::pickLatestRule,
                        LinkedHashMap::new
                ));

        return latestRuleMap.values().stream()
                .sorted(Comparator.comparing(ThresholdRule::getUpdateTime,
                        Comparator.nullsLast(LocalDateTime::compareTo)).reversed())
                .collect(Collectors.toList());
    }

    @Override
    public boolean deleteRule(String ruleId) {
        if (!StringUtils.hasText(ruleId)) {
            throw new IllegalArgumentException("ruleId不能为空");
        }

        LambdaQueryWrapper<ThresholdRule> deleteWrapper = new LambdaQueryWrapper<>();
        deleteWrapper.eq(ThresholdRule::getRuleId, ruleId);
        return thresholdRuleMapper.delete(deleteWrapper) > 0;
    }

    private String buildRuleGroupKey(String greenhouseId, String indicator) {
        String greenhouseKey = greenhouseId == null ? "" : greenhouseId;
        String indicatorKey = indicator == null ? "" : indicator;
        return greenhouseKey + "#" + indicatorKey;
    }

    /**
     * 保留 updateTime 最新的一条规则。
     */
    private ThresholdRule pickLatestRule(ThresholdRule existedRule, ThresholdRule currentRule) {
        LocalDateTime existedUpdateTime = existedRule.getUpdateTime();
        LocalDateTime currentUpdateTime = currentRule.getUpdateTime();

        if (existedUpdateTime == null) {
            return currentRule;
        }
        if (currentUpdateTime == null) {
            return existedRule;
        }
        return currentUpdateTime.isAfter(existedUpdateTime) ? currentRule : existedRule;
    }
}
