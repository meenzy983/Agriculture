package com.greenhouse.controller;

import com.greenhouse.common.result.Result;
import com.greenhouse.dto.request.LinkageRuleSaveRequest;
import com.greenhouse.entity.LinkLog;
import com.greenhouse.service.strategy.LinkageRuleService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/linkage")
public class LinkageRuleController {

    @Autowired
    private LinkageRuleService linkageRuleService;

    /**
     * 6.1 保存/更新联动策略规则
     */
    @PostMapping("/rule")
    public Result<Map<String, Object>> saveRule(@Validated @RequestBody LinkageRuleSaveRequest request) {
        return linkageRuleService.saveOrUpdateRule(request);
    }

    /**
     * 6.2 查询联动控制策略执行日志
     */
    @GetMapping("/log")
    public Result<List<LinkLog>> queryLogs(
            @RequestParam(required = false) String greenhouseId,
            @RequestParam String startTime,
            @RequestParam String endTime,
            @RequestParam(required = false) String linkageId) {

        return linkageRuleService.queryLogs(greenhouseId, startTime, endTime, linkageId);
    }
}