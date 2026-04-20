package com.greenhouse.service.strategy;

import com.alibaba.fastjson2.JSON;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.greenhouse.common.result.Result;
import com.greenhouse.dto.request.TimerRuleSaveRequest;
import com.greenhouse.dto.response.TimerRuleResponse;
import com.greenhouse.entity.DeviceBind;
import com.greenhouse.entity.TimerRule;
import com.greenhouse.mapper.DeviceBindMapper;
import com.greenhouse.mapper.TimerRulesMapper;
import com.greenhouse.mqtt.MqttPublisher;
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
public class TimerTaskService {

    private final TimerRulesMapper timerRulesMapper;
    private final DeviceBindMapper deviceBindMapper;
    private final MqttPublisher mqttPublisher;

    public TimerTaskService(TimerRulesMapper timerRulesMapper,
                            DeviceBindMapper deviceBindMapper,
                            MqttPublisher mqttPublisher) {
        this.timerRulesMapper = timerRulesMapper;
        this.deviceBindMapper = deviceBindMapper;
        this.mqttPublisher = mqttPublisher;
    }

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
            rule.setCreateTime(LocalDateTime.now());
            timerRulesMapper.updateById(rule);
        }

        TimerRuleResponse responseData = new TimerRuleResponse();
        responseData.setTimerId(currentTimerId);
        responseData.setGreenhouseId(request.getGreenhouseId());
        responseData.setDevice(request.getDevice());
        responseData.setAction(request.getAction());
        responseData.setExecuteTime(request.getExecuteTime());
        responseData.setEnable(request.getEnable());
        responseData.setDescription(request.getDescription());
        responseData.setCreateTime(rule.getCreateTime().atZone(ZoneId.systemDefault()).toString());

        return Result.success("定时规则保存成功", responseData);
    }

    /**
     * 获取定时控制规则列表。
     */
    public List<TimerRule> listTimerRules(String greenhouseId) {
        LambdaQueryWrapper<TimerRule> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(StringUtils.hasText(greenhouseId), TimerRule::getGreenhouseId, greenhouseId)
                .orderByDesc(TimerRule::getCreateTime);
        return timerRulesMapper.selectList(queryWrapper);
    }

    /**
     * 根据 timerId 删除定时控制规则。
     */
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
                    if (targetTime.equals(now) || targetTime.isBefore(now)) {
                        shouldExecute = true;
                        rule.setEnable(false);
                        timerRulesMapper.updateById(rule);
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
                        .last("LIMIT 1")
        );

        if (actuator == null) {
            log.warn("Skip timer task because no actuator is bound, greenhouseId={}", greenhouseId);
            return;
        }

        String actionStr = turnOn ? "ON" : "OFF";
        String commandName = "Motor".equalsIgnoreCase(device)
                ? "Agriculture_Control_Motor"
                : "Agriculture_Control_Light";

        Map<String, Object> paras = new LinkedHashMap<>();
        paras.put("Light", "OFF");
        paras.put("Motor", "OFF");
        if ("Motor".equalsIgnoreCase(device)) {
            paras.put("Motor", actionStr);
        }
        if ("Light".equalsIgnoreCase(device)) {
            paras.put("Light", actionStr);
        }

        Map<String, Object> mqttPayload = new LinkedHashMap<>();
        mqttPayload.put("command_name", commandName);
        mqttPayload.put("paras", paras);

        try {
            mqttPublisher.publishCommand(actuator.getDeviceId(), JSON.toJSONString(mqttPayload));
        } catch (MqttException e) {
            throw new RuntimeException(e);
        }

        log.info("Sent timer command [{}] to device [{}]", actionStr, actuator.getDeviceId());
    }
}
