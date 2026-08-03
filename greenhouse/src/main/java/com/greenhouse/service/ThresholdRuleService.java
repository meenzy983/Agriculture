package com.greenhouse.service;

import com.alibaba.fastjson2.JSONObject;
import com.greenhouse.common.result.Result;
import com.greenhouse.dto.request.ThresholdRuleSaveRequest;
import com.greenhouse.dto.response.ThresholdRuleResponse;
import com.greenhouse.entity.LimitRule;

import java.util.List;

public interface ThresholdRuleService {

    Result<ThresholdRuleResponse> saveOrUpdateThreshold(ThresholdRuleSaveRequest request);

    List<LimitRule> listThresholdRules(String greenhouseId);

    boolean deleteThresholdRule(String ruleId);

    void checkAndPushAlarm(String greenhouseId, JSONObject sensorData);
}
