package com.greenhouse.modules.threshold.controller;

import com.greenhouse.common.api.Result;
import com.greenhouse.modules.threshold.dto.ThresholdDeleteRequest;
import com.greenhouse.modules.threshold.entity.ThresholdRule;
import com.greenhouse.modules.threshold.service.ThresholdRuleService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 阈值告警规则接口。
 */
@Slf4j
@RestController
@RequestMapping("/api/threshold")
@RequiredArgsConstructor
public class ThresholdController {

    private final ThresholdRuleService thresholdRuleService;

    /**
     * 获取阈值告警规则列表。
     */
    @GetMapping("/list")
    public Result<List<ThresholdRule>> list(@RequestParam(value = "greenhouseId", required = false) String greenhouseId) {
        try {
            return Result.success("查询成功", thresholdRuleService.listRules(greenhouseId));
        } catch (IllegalArgumentException ex) {
            return Result.fail(400, ex.getMessage());
        } catch (Exception ex) {
            log.error("获取阈值告警规则列表失败，greenhouseId={}", greenhouseId, ex);
            return Result.fail("获取阈值告警规则列表失败");
        }
    }

    /**
     * 删除阈值告警规则。
     */
    @PostMapping("/delete")
    public Result<Boolean> delete(@RequestBody ThresholdDeleteRequest request) {
        try {
            if (request == null || !StringUtils.hasText(request.getRuleId())) {
                return Result.fail(400, "ruleId不能为空");
            }

            boolean deleted = thresholdRuleService.deleteRule(request.getRuleId());
            if (!deleted) {
                return Result.fail(404, "未找到对应的阈值告警规则");
            }
            return Result.success("删除成功", Boolean.TRUE);
        } catch (IllegalArgumentException ex) {
            return Result.fail(400, ex.getMessage());
        } catch (Exception ex) {
            log.error("删除阈值告警规则失败，ruleId={}", request == null ? null : request.getRuleId(), ex);
            return Result.fail("删除阈值告警规则失败");
        }
    }
}
