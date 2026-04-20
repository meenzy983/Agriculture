package com.greenhouse.modules.linkage.controller;

import com.greenhouse.common.api.Result;
import com.greenhouse.modules.linkage.dto.LinkageDeleteRequest;
import com.greenhouse.modules.linkage.entity.LinkageLog;
import com.greenhouse.modules.linkage.service.LinkageService;
import com.greenhouse.modules.linkage.vo.LinkageRuleVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.util.StringUtils;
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

/**
 * 联动控制接口。
 */
@Slf4j
@RestController
@RequestMapping("/api/linkage")
@RequiredArgsConstructor
public class LinkageController {

    private static final DateTimeFormatter DATE_TIME_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final LinkageService linkageService;

    /**
     * 查询联动控制执行日志。
     */
    @GetMapping("/log")
    public Result<List<LinkageLog>> log(@RequestParam(value = "greenhouseId", required = false) String greenhouseId,
                                        @RequestParam(value = "startTime") String startTime,
                                        @RequestParam(value = "endTime") String endTime,
                                        @RequestParam(value = "linkageId", required = false) String linkageId) {
        try {
            if (!StringUtils.hasText(startTime) || !StringUtils.hasText(endTime)) {
                return Result.fail(400, "startTime和endTime不能为空");
            }

            LocalDateTime parsedStartTime = LocalDateTime.parse(startTime, DATE_TIME_FORMATTER);
            LocalDateTime parsedEndTime = LocalDateTime.parse(endTime, DATE_TIME_FORMATTER);

            List<LinkageLog> logList = linkageService.listLogs(greenhouseId, linkageId, parsedStartTime, parsedEndTime);
            return Result.success("查询成功", logList);
        } catch (DateTimeParseException ex) {
            return Result.fail(400, "时间格式错误，请使用 yyyy-MM-dd HH:mm:ss");
        } catch (IllegalArgumentException ex) {
            return Result.fail(400, ex.getMessage());
        } catch (Exception ex) {
            log.error("查询联动控制执行日志失败，greenhouseId={}, startTime={}, endTime={}, linkageId={}",
                    greenhouseId, startTime, endTime, linkageId, ex);
            return Result.fail("查询联动控制执行日志失败");
        }
    }

    /**
     * 获取联动控制规则列表。
     */
    @GetMapping("/list")
    public Result<List<LinkageRuleVO>> list(@RequestParam(value = "greenhouseId", required = false) String greenhouseId) {
        try {
            return Result.success("查询成功", linkageService.listRules(greenhouseId));
        } catch (IllegalArgumentException ex) {
            return Result.fail(400, ex.getMessage());
        } catch (Exception ex) {
            log.error("获取联动控制规则列表失败，greenhouseId={}", greenhouseId, ex);
            return Result.fail("获取联动控制规则列表失败");
        }
    }

    /**
     * 删除联动控制规则。
     */
    @PostMapping("/delete")
    public Result<Boolean> delete(@RequestBody LinkageDeleteRequest request) {
        try {
            if (request == null || !StringUtils.hasText(request.getLinkageId())) {
                return Result.fail(400, "linkageId不能为空");
            }

            boolean deleted = linkageService.deleteRule(request.getLinkageId());
            if (!deleted) {
                return Result.fail(404, "未找到对应的联动控制规则");
            }
            return Result.success("删除成功", Boolean.TRUE);
        } catch (IllegalArgumentException ex) {
            return Result.fail(400, ex.getMessage());
        } catch (Exception ex) {
            log.error("删除联动控制规则失败，linkageId={}", request == null ? null : request.getLinkageId(), ex);
            return Result.fail("删除联动控制规则失败");
        }
    }
}
