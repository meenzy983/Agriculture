package com.greenhouse.control;

import com.greenhouse.common.result.Result;
import com.greenhouse.common.util.AuditLogger;
import com.greenhouse.common.util.JwtUtils;
import com.greenhouse.dto.request.TimerDeleteRequest;
import com.greenhouse.dto.request.TimerRuleSaveRequest;
import com.greenhouse.dto.response.TimerRuleResponse;
import com.greenhouse.entity.TimerRule;
import com.greenhouse.control.strategy.TimerTaskService;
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
@RequestMapping("/api/timer")
@Tag(name = "定时控制", description = "设备定时控制规则管理接口")
public class TimerRuleController {

    @Autowired
    private TimerTaskService timerTaskService;

    @PostMapping("/rule")
    @Operation(summary = "保存或更新定时规则", description = "创建或更新设备定时控制规则")
    public Result<TimerRuleResponse> saveTimerRule(
            @Parameter(description = "定时规则信息", required = true) @Validated @RequestBody TimerRuleSaveRequest request,
            HttpServletRequest httpRequest) {
        Result<TimerRuleResponse> result = timerTaskService.saveOrUpdateTimerRule(request);
        if (result.getCode() == 200) {
            String username = extractUsername(httpRequest);
            String op = (request.getTimerId() != null) ? "UPDATE" : "CREATE";
            AuditLogger.logRuleChange(username, "timer",
                    result.getData() != null ? result.getData().getTimerId() : "unknown", op);
        }
        return result;
    }

    @GetMapping("/list")
    @Operation(summary = "获取定时规则列表", description = "获取指定大棚的定时控制规则列表")
    public Result<List<TimerRule>> listTimerRules(
            @Parameter(description = "大棚ID") @RequestParam(required = false) String greenhouseId) {
        try {
            List<TimerRule> ruleList = timerTaskService.listTimerRules(greenhouseId);
            return Result.success("定时控制规则查询成功", ruleList);
        } catch (Exception ex) {
            log.error("Failed to query timer rules, greenhouseId={}", greenhouseId, ex);
            return Result.error(500, "定时控制规则查询失败");
        }
    }

    @PostMapping("/delete")
    @Operation(summary = "删除定时规则", description = "根据规则ID删除定时控制规则")
    public Result<Boolean> deleteTimerRule(
            @Parameter(description = "删除请求", required = true) @RequestBody TimerDeleteRequest request,
            HttpServletRequest httpRequest) {
        if (request == null || !StringUtils.hasText(request.getTimerId())) {
            return Result.error(400, "timerId不能为空");
        }

        try {
            boolean deleted = timerTaskService.deleteTimerRule(request.getTimerId());
            if (deleted) {
                AuditLogger.logRuleChange(extractUsername(httpRequest), "timer",
                        request.getTimerId(), "DELETE");
            }
            if (!deleted) {
                return Result.error(404, "未找到对应的定时控制规则");
            }
            return Result.success("定时控制规则删除成功", Boolean.TRUE);
        } catch (IllegalArgumentException ex) {
            return Result.error(400, ex.getMessage());
        } catch (Exception ex) {
            log.error("Failed to delete timer rule, timerId={}", request.getTimerId(), ex);
            return Result.error(500, "定时控制规则删除失败");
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
