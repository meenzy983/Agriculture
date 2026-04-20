package com.greenhouse.controller;

import com.greenhouse.common.result.Result;
import com.greenhouse.dto.request.ThresholdDeleteRequest;
import com.greenhouse.dto.request.ThresholdRuleSaveRequest;
import com.greenhouse.dto.response.ThresholdRuleResponse;
import com.greenhouse.entity.LimitRule;
import com.greenhouse.service.alarm.ThresholdRuleService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.util.StringUtils;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Slf4j
@RestController
@RequestMapping("/api")
public class ThresholdController {

    @Autowired
    private ThresholdRuleService thresholdRuleService;

    @PostMapping("/threshold")
    public Result<ThresholdRuleResponse> saveThreshold(@Validated @RequestBody ThresholdRuleSaveRequest request) {
        return thresholdRuleService.saveOrUpdateThreshold(request);
    }

    /**
     * 4.2 获取阈值告警规则列表。
     */
    @GetMapping("/threshold/list")
    public Result<List<LimitRule>> listThresholdRules(@RequestParam(required = false) String greenhouseId) {
        try {
            List<LimitRule> ruleList = thresholdRuleService.listThresholdRules(greenhouseId);
            return Result.success("阈值告警规则查询成功", ruleList);
        } catch (Exception ex) {
            log.error("Failed to query threshold rules, greenhouseId={}", greenhouseId, ex);
            return Result.error(500, "阈值告警规则查询失败");
        }
    }

    /**
     * 4.3 删除阈值告警规则。
     */
    @PostMapping("/threshold/delete")
    public Result<Boolean> deleteThresholdRule(@RequestBody ThresholdDeleteRequest request) {
        if (request == null || !StringUtils.hasText(request.getRuleId())) {
            return Result.error(400, "ruleId不能为空");
        }

        try {
            boolean deleted = thresholdRuleService.deleteThresholdRule(request.getRuleId());
            if (!deleted) {
                return Result.error(404, "未找到对应的阈值告警规则");
            }
            return Result.success("阈值告警规则删除成功", Boolean.TRUE);
        } catch (IllegalArgumentException ex) {
            return Result.error(400, ex.getMessage());
        } catch (Exception ex) {
            log.error("Failed to delete threshold rule, ruleId={}", request.getRuleId(), ex);
            return Result.error(500, "阈值告警规则删除失败");
        }
    }
}
