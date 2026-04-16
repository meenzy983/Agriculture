package com.greenhouse.service.strategy;

import com.greenhouse.common.result.Result;
import com.greenhouse.dto.request.TimerRuleSaveRequest;
import com.greenhouse.dto.response.TimerRuleResponse;
import com.greenhouse.entity.TimerRule;
import com.greenhouse.mapper.TimerRulesMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.support.CronExpression;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.UUID;

@Service
public class TimerTaskService {

    @Autowired
    private TimerRulesMapper timerRulesMapper;

    public Result<TimerRuleResponse> saveOrUpdateTimerRule(TimerRuleSaveRequest request) {

        // 1. 校验执行时间格式
        String executeTime = request.getExecuteTime();
        // 如果包含空格，则认为是 Cron 表达式进行校验
        if (executeTime.contains(" ")) {
            if (!CronExpression.isValidExpression(executeTime)) {
                // 返回 500 错误响应
                return Result.error(500, "error: Cron表达式格式无效");
            }
        } else {
            // 如果是单次执行，需要尝试解析为 ISO 8601 时间格式以防乱填
            try {
                ZonedDateTime.parse(executeTime);
            } catch (Exception e) {
                return Result.error(500, "error: 单次执行时间格式无效，需符合ISO 8601标准");
            }
        }

        // 2. 构造实体对象
        TimerRule rule = new TimerRule();
        rule.setGreenhouseId(request.getGreenhouseId());
        rule.setDevice(request.getDevice());
        rule.setAction(request.getAction());
        rule.setExecuteTime(request.getExecuteTime());
        rule.setEnable(request.getEnable());
        rule.setDescription(request.getDescription());

        // 3. 判断是新增还是更新
        String currentTimerId = request.getTimerId();
        if (currentTimerId == null || currentTimerId.isEmpty()) {
            currentTimerId = "timer_" + UUID.randomUUID().toString().substring(0, 8);
            rule.setTimerId(currentTimerId);
            rule.setCreateTime(LocalDateTime.now());
            timerRulesMapper.insert(rule);
        } else {
            rule.setTimerId(currentTimerId);
            // 更新时如果不希望覆盖原创建时间，可以先查询再更新，这里为了简便直接以当前时间为准，或在 Mapper 中配置不更新该字段
            rule.setCreateTime(LocalDateTime.now());
            timerRulesMapper.updateById(rule);
        }

        // 4. 构建返回数据
        TimerRuleResponse responseData = new TimerRuleResponse();
        responseData.setTimerId(currentTimerId);
        responseData.setGreenhouseId(request.getGreenhouseId());
        responseData.setDevice(request.getDevice());
        responseData.setAction(request.getAction());
        responseData.setExecuteTime(request.getExecuteTime());
        responseData.setEnable(request.getEnable());
        responseData.setDescription(request.getDescription());
        responseData.setCreateTime(rule.getCreateTime().atZone(ZoneId.systemDefault()));

        return Result.success("定时规则保存成功", responseData);
    }
}