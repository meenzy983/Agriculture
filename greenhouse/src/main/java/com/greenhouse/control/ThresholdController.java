package com.greenhouse.control;

import com.greenhouse.common.result.Result;
import com.greenhouse.common.util.AuditLogger;
import com.greenhouse.common.util.JwtUtils;
import com.greenhouse.dto.request.ThresholdDeleteRequest;
import com.greenhouse.dto.request.ThresholdRuleSaveRequest;
import com.greenhouse.dto.response.ThresholdRuleResponse;
import com.greenhouse.entity.LimitRule;
import com.greenhouse.control.alarm.ThresholdRuleService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.util.StringUtils;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Slf4j
@RestController
@RequestMapping("/api/threshold")
@Tag(name = "阈值告警", description = "传感器阈值告警规则管理接口")
public class ThresholdController {

    @Autowired
    private ThresholdRuleService thresholdRuleService;

    @PostMapping("")
    @Operation(summary = "保存或更新阈值规则", description = "创建或更新传感器阈值告警规则")
    public Result<ThresholdRuleResponse> saveThreshold(
            @Parameter(description = "阈值规则信息", required = true) @Validated @RequestBody ThresholdRuleSaveRequest request,
            HttpServletRequest httpRequest) {
        Result<ThresholdRuleResponse> result = thresholdRuleService.saveOrUpdateThreshold(request);
        if (result.getCode() == 200) {
            String username = extractUsername(httpRequest);
            String op = (request.getRuleId() != null) ? "UPDATE" : "CREATE";
            AuditLogger.logRuleChange(username, "threshold",
                    result.getData() != null ? result.getData().getRuleId() : "unknown", op);
        }
        return result;
    }

    @GetMapping("/list")
    @Operation(summary = "获取阈值规则列表", description = "获取指定大棚的阈值告警规则列表")
    public Result<List<LimitRule>> listThresholdRules(
            @Parameter(description = "大棚ID") @RequestParam(required = false) String greenhouseId) {
        try {
            List<LimitRule> ruleList = thresholdRuleService.listThresholdRules(greenhouseId);
            return Result.success("阈值告警规则查询成功", ruleList);
        } catch (Exception ex) {
            log.error("Failed to query threshold rules, greenhouseId={}", greenhouseId, ex);
            return Result.error(500, "阈值告警规则查询失败");
        }
    }

    @PostMapping("/delete")
    @Operation(summary = "删除阈值规则", description = "根据规则ID删除阈值告警规则")
    public Result<Boolean> deleteThresholdRule(
            @Parameter(description = "删除请求", required = true) @RequestBody ThresholdDeleteRequest request,
            HttpServletRequest httpRequest) {
        if (request == null || !StringUtils.hasText(request.getRuleId())) {
            return Result.error(400, "ruleId不能为空");
        }

        try {
            boolean deleted = thresholdRuleService.deleteThresholdRule(request.getRuleId());
            if (deleted) {
                AuditLogger.logRuleChange(extractUsername(httpRequest), "threshold",
                        request.getRuleId(), "DELETE");
            }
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

    private String extractUsername(HttpServletRequest request) {
        String token = request.getHeader("Authorization");
        if (token != null && token.startsWith("Bearer ")) {
            String username = JwtUtils.verifyToken(token.substring(7));
            return username != null ? username : "unknown";
        }
        return "unknown";
    }
}
