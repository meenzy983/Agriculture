package com.greenhouse.modules.timer.controller;

import com.greenhouse.common.api.Result;
import com.greenhouse.modules.timer.dto.TimerDeleteRequest;
import com.greenhouse.modules.timer.entity.TimerRule;
import com.greenhouse.modules.timer.service.TimerRuleService;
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
 * 定时控制规则接口。
 */
@Slf4j
@RestController
@RequestMapping("/api/timer")
@RequiredArgsConstructor
public class TimerController {

    private final TimerRuleService timerRuleService;

    /**
     * 获取定时控制规则列表。
     */
    @GetMapping("/list")
    public Result<List<TimerRule>> list(@RequestParam(value = "greenhouseId", required = false) String greenhouseId) {
        try {
            return Result.success("查询成功", timerRuleService.listRules(greenhouseId));
        } catch (IllegalArgumentException ex) {
            return Result.fail(400, ex.getMessage());
        } catch (Exception ex) {
            log.error("获取定时控制规则列表失败，greenhouseId={}", greenhouseId, ex);
            return Result.fail("获取定时控制规则列表失败");
        }
    }

    /**
     * 删除定时控制规则。
     */
    @PostMapping("/delete")
    public Result<Boolean> delete(@RequestBody TimerDeleteRequest request) {
        try {
            if (request == null || !StringUtils.hasText(request.getTimerId())) {
                return Result.fail(400, "timerId不能为空");
            }

            boolean deleted = timerRuleService.deleteRule(request.getTimerId());
            if (!deleted) {
                return Result.fail(404, "未找到对应的定时控制规则");
            }
            return Result.success("删除成功", Boolean.TRUE);
        } catch (IllegalArgumentException ex) {
            return Result.fail(400, ex.getMessage());
        } catch (Exception ex) {
            log.error("删除定时控制规则失败，timerId={}", request == null ? null : request.getTimerId(), ex);
            return Result.fail("删除定时控制规则失败");
        }
    }
}
