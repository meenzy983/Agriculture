package com.greenhouse.controller;

import com.greenhouse.common.result.Result;
import com.greenhouse.dto.request.TimerDeleteRequest;
import com.greenhouse.dto.request.TimerRuleSaveRequest;
import com.greenhouse.dto.response.TimerRuleResponse;
import com.greenhouse.entity.TimerRule;
import com.greenhouse.service.strategy.TimerTaskService;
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
public class TimerRuleController {

    @Autowired
    private TimerTaskService timerTaskService;

    /**
     * 保存或更新定时控制规则。
     */
    @PostMapping("/timer/rule")
    public Result<TimerRuleResponse> saveTimerRule(@Validated @RequestBody TimerRuleSaveRequest request) {
        return timerTaskService.saveOrUpdateTimerRule(request);
    }

    /**
     * 5.2 获取定时控制规则列表。
     */
    @GetMapping("/timer/list")
    public Result<List<TimerRule>> listTimerRules(@RequestParam(required = false) String greenhouseId) {
        try {
            List<TimerRule> ruleList = timerTaskService.listTimerRules(greenhouseId);
            return Result.success("定时控制规则查询成功", ruleList);
        } catch (Exception ex) {
            log.error("Failed to query timer rules, greenhouseId={}", greenhouseId, ex);
            return Result.error(500, "定时控制规则查询失败");
        }
    }

    /**
     * 5.3 删除定时控制规则。
     */
    @PostMapping("/timer/delete")
    public Result<Boolean> deleteTimerRule(@RequestBody TimerDeleteRequest request) {
        if (request == null || !StringUtils.hasText(request.getTimerId())) {
            return Result.error(400, "timerId不能为空");
        }

        try {
            boolean deleted = timerTaskService.deleteTimerRule(request.getTimerId());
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
}
