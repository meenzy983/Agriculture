package com.greenhouse.controller;

import com.greenhouse.common.result.Result;
import com.greenhouse.dto.request.ThresholdRuleSaveRequest;
import com.greenhouse.dto.response.ThresholdRuleResponse;
import com.greenhouse.service.alarm.ThresholdRuleService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
public class ThresholdController {

    @Autowired
    private ThresholdRuleService thresholdRuleService;

    @PostMapping("/threshold")
    public Result<ThresholdRuleResponse> saveThreshold(@Validated @RequestBody ThresholdRuleSaveRequest request) {
        return thresholdRuleService.saveOrUpdateThreshold(request);
    }
}