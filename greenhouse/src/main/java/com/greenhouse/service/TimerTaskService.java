package com.greenhouse.service;

import com.greenhouse.common.result.Result;
import com.greenhouse.dto.request.TimerRuleSaveRequest;
import com.greenhouse.dto.response.TimerRuleResponse;
import com.greenhouse.entity.TimerRule;

import java.util.List;

public interface TimerTaskService {

    Result<TimerRuleResponse> saveOrUpdateTimerRule(TimerRuleSaveRequest request);

    List<TimerRule> listTimerRules(String greenhouseId);

    boolean deleteTimerRule(String timerId);
}
