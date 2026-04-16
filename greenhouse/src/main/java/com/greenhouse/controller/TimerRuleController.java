package com.greenhouse.controller;

import com.greenhouse.common.result.Result;
import com.greenhouse.dto.request.TimerRuleSaveRequest;
import com.greenhouse.dto.response.TimerRuleResponse;
import com.greenhouse.service.strategy.TimerTaskService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
public class TimerRuleController {

    @Autowired
    private TimerTaskService timerTaskService;

    /**
     * 保存/更新定时控制策略规则
     */
    @PostMapping("/timer/rule")
    public Result<TimerRuleResponse> saveTimerRule(@Validated @RequestBody TimerRuleSaveRequest request) {
        return timerTaskService.saveOrUpdateTimerRule(request);
    }
}