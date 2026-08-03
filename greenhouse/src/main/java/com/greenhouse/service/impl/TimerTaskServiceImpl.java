package com.greenhouse.service.impl;
import com.greenhouse.service.TimerTaskService;

import com.alibaba.fastjson2.JSON;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.greenhouse.common.result.Result;
import com.greenhouse.dto.request.TimerRuleSaveRequest;
import com.greenhouse.dto.response.TimerRuleResponse;
import com.greenhouse.entity.DeviceBind;
import com.greenhouse.entity.TimerRule;
import com.greenhouse.mapper.DeviceBindMapper;
import com.greenhouse.mapper.TimerRulesMapper;
import com.greenhouse.mqtt.MqttGateway;
import com.greenhouse.util.DeviceTopicUtil;
import lombok.extern.slf4j.Slf4j;
import org.eclipse.paho.client.mqttv3.MqttException;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.scheduling.support.CronExpression;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Slf4j
@Service
public class TimerTaskServiceImpl implements TimerTaskService {

    private final TimerRulesMapper timerRulesMapper;
    private final DeviceBindMapper deviceBindMapper;
    private final MqttGateway mqttGateway;

    public TimerTaskServiceImpl(TimerRulesMapper timerRulesMapper,
                            DeviceBindMapper deviceBindMapper,
                            MqttGateway mqttGateway) {
        this.timerRulesMapper = timerRulesMapper;
        this.deviceBindMapper = deviceBindMapper;
        this.mqttGateway = mqttGateway;
    }

    @Override
    public Result<TimerRuleResponse> saveOrUpdateTimerRule(TimerRuleSaveRequest request) {
        String executeTime = request.getExecuteTime();
        if (executeTime.contains(" ")) {
            if (!CronExpression.isValidExpression(executeTime)) {
                return Result.error(500, "error: Cron表达式格式无效");
            }
        } else {
            try {
                ZonedDateTime.parse(executeTime);
            } catch (Exception e) {
                return Result.error(500, "error: 单次执行时间格式无效，需符合ISO 8601标准");
            }
        }

        TimerRule rule = new TimerRule();
        rule.setGreenhouseId(request.getGreenhouseId());
        rule.setDevice(request.getDevice());
        rule.setAction(request.getAction());
        rule.setExecuteTime(request.getExecuteTime());
        rule.setEnable(request.getEnable());
        rule.setDescription(request.getDescription());

        String currentTimerId = request.getTimerId();
        if (!StringUtils.hasText(currentTimerId)) {
            currentTimerId = "timer_" + UUID.randomUUID().toString().substring(0, 8);
            rule.setTimerId(currentTimerId);
            rule.setCreateTime(LocalDateTime.now());
            timerRulesMapper.insert(rule);
        } else {
            rule.setTimerId(currentTimerId);
            timerRulesMapper.updateById(rule);
            // 更新后重新查询获取 createTime
            rule = timerRulesMapper.selectById(currentTimerId);
        }

        TimerRuleResponse responseData = new TimerRuleResponse();
        responseData.setTimerId(currentTimerId);
        responseData.setGreenhouseId(request.getGreenhouseId());
        responseData.setDevice(request.getDevice());
        responseData.setAction(request.getAction());
        responseData.setExecuteTime(request.getExecuteTime());
        responseData.setEnable(request.getEnable());
        responseData.setDescription(request.getDescription());
        if (rule != null && rule.getCreateTime() != null) {
            responseData.setCreateTime(rule.getCreateTime().atZone(ZoneId.systemDefault()).toString());
        }

        return Result.success("定时规则保存成功", responseData);
    }

    /**
     * 获取定时控制规则列表。
     */
    @Override
    public List<TimerRule> listTimerRules(String greenhouseId) {
        LambdaQueryWrapper<TimerRule> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(StringUtils.hasText(greenhouseId), TimerRule::getGreenhouseId, greenhouseId)
                .orderByDesc(TimerRule::getCreateTime);
        return timerRulesMapper.selectList(queryWrapper);
    }

    /**
     * 根据 timerId 删除定时控制规则。
     */
    @Override
    public boolean deleteTimerRule(String timerId) {
        if (!StringUtils.hasText(timerId)) {
            throw new IllegalArgumentException("timerId不能为空");
        }

        LambdaQueryWrapper<TimerRule> deleteWrapper = new LambdaQueryWrapper<>();
        deleteWrapper.eq(TimerRule::getTimerId, timerId);
        return timerRulesMapper.delete(deleteWrapper) > 0;
    }

    @Scheduled(cron = "0 * * * * ?")
    public void executeTimerTasks() {
        ZonedDateTime now = ZonedDateTime.now().truncatedTo(ChronoUnit.MINUTES);

        List<TimerRule> rules = timerRulesMapper.selectList(
                new LambdaQueryWrapper<TimerRule>().eq(TimerRule::getEnable, true)
        );

        for (TimerRule rule : rules) {
            try {
                boolean shouldExecute = false;
                String executeTime = rule.getExecuteTime();

                if (executeTime.contains(" ")) {
                    CronExpression cron = CronExpression.parse(executeTime);
                    ZonedDateTime nextTime = cron.next(now.minusSeconds(1));
                    if (nextTime != null && nextTime.truncatedTo(ChronoUnit.MINUTES).equals(now)) {
                        shouldExecute = true;
                    }
                } else {
                    ZonedDateTime targetTime = ZonedDateTime.parse(executeTime).truncatedTo(ChronoUnit.MINUTES);
                    if (targetTime.equals(now)) {
                        // 原子性地禁用规则，防止竞态条件导致重复执行
                        TimerRule updateRule = new TimerRule();
                        updateRule.setEnable(false);
                        int updated = timerRulesMapper.update(updateRule,
                            new LambdaQueryWrapper<TimerRule>()
                                .eq(TimerRule::getTimerId, rule.getTimerId())
                                .eq(TimerRule::getEnable, true)
                        );
                        if (updated > 0) {
                            shouldExecute = true;
                        }
                    }
                }

                if (shouldExecute) {
                    log.info("Triggered timer task, greenhouseId={}, device={}, action={}",
                            rule.getGreenhouseId(), rule.getDevice(), rule.getAction() ? "ON" : "OFF");
                    executeDirectCommand(rule.getGreenhouseId(), rule.getDevice(), rule.getAction());
                }
            } catch (Exception e) {
                log.error("Failed to execute timer task, timerId={}, error={}", rule.getTimerId(), e.getMessage(), e);
            }
        }
    }

    private void executeDirectCommand(String greenhouseId, String device, Boolean turnOn) {
        DeviceBind actuator = deviceBindMapper.selectOne(
                new LambdaQueryWrapper<DeviceBind>()
                        .eq(DeviceBind::getGreenhouseId, greenhouseId)
                        .eq(DeviceBind::getDeviceType, "actuator")
                        .last("LIMIT 1")
        );

        if (actuator == null) {
            log.warn("Skip timer task because no actuator is bound, greenhouseId={}", greenhouseId);
            return;
        }

        String actionStr = turnOn ? "ON" : "OFF";
        // 统一复用指令名映射：Motor/Pump/Curtain/Light 各自对应正确的指令（原实现会把 Pump/Curtain 误发成灯控）
        String commandName = DeviceTopicUtil.buildCommandName(device);

        // 只发送当前设备的状态变更，不重置其他设备
        Map<String, Object> paras = new LinkedHashMap<>();
        paras.put(device, actionStr);

        Map<String, Object> mqttPayload = new LinkedHashMap<>();
        mqttPayload.put("command_name", commandName);
        mqttPayload.put("paras", paras);

        try {
            mqttGateway.publishCommand(actuator.getDeviceId(), JSON.toJSONString(mqttPayload));
        } catch (MqttException e) {
            throw new RuntimeException(e);
        }

        log.info("Sent timer command [{}] to device [{}]", actionStr, actuator.getDeviceId());
    }
}
