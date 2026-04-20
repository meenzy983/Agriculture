package com.greenhouse.controller;

import com.greenhouse.common.result.Result;
import com.greenhouse.dto.request.LinkageDeleteRequest;
import com.greenhouse.dto.request.LinkageRuleSaveRequest;
import com.greenhouse.dto.response.LinkageRuleListResponse;
import com.greenhouse.entity.LinkLog;
import com.greenhouse.service.strategy.LinkageRuleService;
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

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Map;

@Slf4j
@RestController
@RequestMapping("/api/linkage")
public class LinkageRuleController {

    private static final DateTimeFormatter DATE_TIME_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    @Autowired
    private LinkageRuleService linkageRuleService;

    /**
     * 6.1 保存或更新联动规则。
     */
    @PostMapping("/rule")
    public Result<Map<String, Object>> saveRule(@Validated @RequestBody LinkageRuleSaveRequest request) {
        return linkageRuleService.saveOrUpdateRule(request);
    }

    /**
     * 6.2 查询联动控制策略执行日志。
     */
    @GetMapping("/log")
    public Result<List<LinkLog>> queryLogs(
            @RequestParam(required = false) String greenhouseId,
            @RequestParam String startTime,
            @RequestParam String endTime,
            @RequestParam(required = false) String linkageId) {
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

    /**
     * 6.3 获取联动规则列表。
     */
    @GetMapping("/list")
    public Result<List<LinkageRuleListResponse>> listRules(@RequestParam(required = false) String greenhouseId) {
        try {
            List<LinkageRuleListResponse> ruleList = linkageRuleService.listLinkageRules(greenhouseId);
            return Result.success("联动规则查询成功", ruleList);
        } catch (Exception ex) {
            log.error("Failed to query linkage rules, greenhouseId={}", greenhouseId, ex);
            return Result.error(500, "联动规则查询失败");
        }
    }

    /**
     * 6.4 删除联动规则。
     */
    @PostMapping("/delete")
    public Result<Boolean> deleteRule(@RequestBody LinkageDeleteRequest request) {
        if (request == null || !StringUtils.hasText(request.getLinkageId())) {
            return Result.error(400, "linkageId不能为空");
        }

        try {
            boolean deleted = linkageRuleService.deleteLinkageRule(request.getLinkageId());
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
}
