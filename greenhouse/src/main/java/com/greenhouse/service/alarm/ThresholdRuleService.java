package com.greenhouse.service.alarm;

import com.greenhouse.common.result.Result;
import com.greenhouse.dto.request.ThresholdRuleSaveRequest;
import com.greenhouse.dto.response.ThresholdRuleResponse;
import com.greenhouse.entity.LimitRule;
import com.greenhouse.mapper.LimitRulesMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.UUID;

@Service
public class ThresholdRuleService {

    @Autowired
    private LimitRulesMapper limitRulesMapper;

    public Result<ThresholdRuleResponse> saveOrUpdateThreshold(ThresholdRuleSaveRequest request) {
        // 校验逻辑
        if (request.getMinValue() != null && request.getMaxValue() != null) {
            if (request.getMinValue() > request.getMaxValue()) {
                return Result.error(500, "error: 阈值设置无效（最小值不能大于最大值）");
            }
        }

        LimitRule rule = new LimitRule();
        rule.setGreenhouseId(request.getGreenhouseId());
        rule.setIndicator(request.getIndicator());
        rule.setMinValue(request.getMinValue());
        rule.setMaxValue(request.getMaxValue());
        rule.setEnable(request.getEnable());
        rule.setUpdateTime(LocalDateTime.now());

        String currentRuleId = request.getRuleId();
        if (currentRuleId == null || currentRuleId.isEmpty()) {
            currentRuleId = "rule_" + request.getIndicator().toLowerCase() + "_" + UUID.randomUUID().toString().substring(0, 8);
            rule.setRuleId(currentRuleId);
            limitRulesMapper.insert(rule);
        } else {
            rule.setRuleId(currentRuleId);
            limitRulesMapper.updateById(rule);
        }

        // 构造返回数据
        ThresholdRuleResponse responseData = new ThresholdRuleResponse();
        responseData.setRuleId(currentRuleId);
        responseData.setGreenhouseId(request.getGreenhouseId());
        responseData.setIndicator(request.getIndicator());
        responseData.setMinValue(request.getMinValue());
        responseData.setMaxValue(request.getMaxValue());
        responseData.setEnable(request.getEnable());
        responseData.setUpdateTime(rule.getUpdateTime().atZone(ZoneId.systemDefault()));

        return Result.success("规则保存成功", responseData);
    }
}