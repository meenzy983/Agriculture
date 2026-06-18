package com.greenhouse.control;

import com.greenhouse.common.result.Result;
import com.greenhouse.common.util.AuditLogger;
import com.greenhouse.common.util.JwtUtils;
import com.greenhouse.dto.request.LinkageDeleteRequest;
import com.greenhouse.dto.request.LinkageRuleSaveRequest;
import com.greenhouse.dto.response.LinkageRuleListResponse;
import com.greenhouse.entity.LinkLog;
import com.greenhouse.control.strategy.LinkageRuleService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.util.StringUtils;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Map;

@Slf4j
@RestController
@RequestMapping("/api/linkage")
@Tag(name = "联动规则", description = "设备联动控制规则管理接口")
public class LinkageRuleController {

    private static final DateTimeFormatter DATE_TIME_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    @Autowired
    private LinkageRuleService linkageRuleService;

    @PostMapping("/rule")
    @Operation(summary = "保存或更新联动规则", description = "创建新的联动规则或更新已有规则")
    public Result<Map<String, Object>> saveRule(
            @Parameter(description = "联动规则信息", required = true) @Validated @RequestBody LinkageRuleSaveRequest request,
            HttpServletRequest httpRequest) {
        Result<Map<String, Object>> result = linkageRuleService.saveOrUpdateRule(request);
        if (result.getCode() == 200) {
            String username = extractUsername(httpRequest);
            String op = (request.getLinkageId() != null) ? "UPDATE" : "CREATE";
            String ruleId = result.getData() != null ? (String) result.getData().get("linkageId") : "unknown";
            AuditLogger.logRuleChange(username, "linkage", ruleId != null ? ruleId : "unknown", op);
        }
        return result;
    }

    @GetMapping("/log")
    @Operation(summary = "查询联动日志", description = "查询联动控制策略的执行日志")
    public Result<List<LinkLog>> queryLogs(
            @Parameter(description = "大棚ID") @RequestParam(required = false) String greenhouseId,
            @Parameter(description = "开始时间 (yyyy-MM-dd HH:mm:ss)", required = true) @RequestParam String startTime,
            @Parameter(description = "结束时间 (yyyy-MM-dd HH:mm:ss)", required = true) @RequestParam String endTime,
            @Parameter(description = "联动规则ID") @RequestParam(required = false) String linkageId) {
        if (!StringUtils.hasText(startTime) || !StringUtils.hasText(endTime)) {
            return Result.error(400, "startTime和endTime不能为空");
        }

        try {
            LocalDateTime parsedStartTime = LocalDateTime.parse(startTime, DATE_TIME_FORMATTER);
            LocalDateTime parsedEndTime = LocalDateTime.parse(endTime, DATE_TIME_FORMATTER);
            List<LinkLog> logList = linkageRuleService.listLinkLogs(greenhouseId, parsedStartTime, parsedEndTime, linkageId);
            return Result.success("联动日志查询成功", logList);
        } catch (DateTimeParseException ex) {
            return Result.error(400, "时间格式错误，请使用 yyyy-MM-dd HH:mm:ss");
        } catch (IllegalArgumentException ex) {
            return Result.error(400, ex.getMessage());
        } catch (Exception ex) {
            log.error("Failed to query linkage logs, greenhouseId={}, startTime={}, endTime={}, linkageId={}",
                    greenhouseId, startTime, endTime, linkageId, ex);
            return Result.error(500, "联动日志查询失败");
        }
    }

    @GetMapping("/list")
    @Operation(summary = "获取联动规则列表", description = "获取指定大棚的联动规则列表")
    public Result<List<LinkageRuleListResponse>> listRules(
            @Parameter(description = "大棚ID") @RequestParam(required = false) String greenhouseId) {
        try {
            List<LinkageRuleListResponse> ruleList = linkageRuleService.listLinkageRules(greenhouseId);
            return Result.success("联动规则查询成功", ruleList);
        } catch (Exception ex) {
            log.error("Failed to query linkage rules, greenhouseId={}", greenhouseId, ex);
            return Result.error(500, "联动规则查询失败");
        }
    }

    @PostMapping("/delete")
    @Operation(summary = "删除联动规则", description = "根据联动规则ID删除指定规则")
    public Result<Boolean> deleteRule(
            @Parameter(description = "删除请求", required = true) @RequestBody LinkageDeleteRequest request,
            HttpServletRequest httpRequest) {
        if (request == null || !StringUtils.hasText(request.getLinkageId())) {
            return Result.error(400, "linkageId不能为空");
        }

        try {
            boolean deleted = linkageRuleService.deleteLinkageRule(request.getLinkageId());
            if (deleted) {
                AuditLogger.logRuleChange(extractUsername(httpRequest), "linkage",
                        request.getLinkageId(), "DELETE");
            }
            if (!deleted) {
                return Result.error(404, "未找到对应的联动规则");
            }
            return Result.success("联动规则删除成功", Boolean.TRUE);
        } catch (IllegalArgumentException ex) {
            return Result.error(400, ex.getMessage());
        } catch (Exception ex) {
            log.error("Failed to delete linkage rule, linkageId={}", request.getLinkageId(), ex);
            return Result.error(500, "联动规则删除失败");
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
