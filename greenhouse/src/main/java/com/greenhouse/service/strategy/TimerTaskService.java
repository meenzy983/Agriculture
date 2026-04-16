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
    // 💡 引入了查设备和发 MQTT 的组件
    private final DeviceBindMapper deviceBindMapper;
    private final MqttPublisher mqttPublisher;

    public TimerTaskService(TimerRulesMapper timerRulesMapper, DeviceBindMapper deviceBindMapper, MqttPublisher mqttPublisher) {
        this.timerRulesMapper = timerRulesMapper;
        this.deviceBindMapper = deviceBindMapper;
        this.mqttPublisher = mqttPublisher;
    }

    public Result<TimerRuleResponse> saveOrUpdateTimerRule(TimerRuleSaveRequest request) {
        // ... 原本的校验和保存逻辑（保持不动）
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
        if (currentTimerId == null || currentTimerId.isEmpty()) {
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
        responseData.setCreateTime(rule.getCreateTime().atZone(ZoneId.systemDefault()));

        return Result.success("定时规则保存成功", responseData);
    }

    // ================== 下面是全新的定时执行引擎 ==================

    /**
     * 💡 核心大脑：每分钟的第 0 秒，准时触发一次检查
     */
    @Scheduled(cron = "0 * * * * ?")
    public void executeTimerTasks() {
        // 抹除秒数，方便精确到分钟的比对
        ZonedDateTime now = ZonedDateTime.now().truncatedTo(ChronoUnit.MINUTES);

        // 查出所有状态为开启 (enable = true) 的规则
        List<TimerRule> rules = timerRulesMapper.selectList(
                new LambdaQueryWrapper<TimerRule>().eq(TimerRule::getEnable, true)
        );

        for (TimerRule rule : rules) {
            try {
                boolean shouldExecute = false;
                String executeTime = rule.getExecuteTime();

                if (executeTime.contains(" ")) {
                    // 【处理 Cron 周期规则】
                    CronExpression cron = CronExpression.parse(executeTime);
                    ZonedDateTime nextTime = cron.next(now.minusSeconds(1));
                    // 如果这分钟刚好命中 Cron 表达式，就执行
                    if (nextTime != null && nextTime.truncatedTo(ChronoUnit.MINUTES).equals(now)) {
                        shouldExecute = true;
                    }
                } else {
                    // 【处理单次 ISO 时间规则】
                    ZonedDateTime targetTime = ZonedDateTime.parse(executeTime).truncatedTo(ChronoUnit.MINUTES);
                    // 如果设定的时间已经到了，或者错过了（补偿执行）
                    if (targetTime.equals(now) || targetTime.isBefore(now)) {
                        shouldExecute = true;
                        // 💡 单次任务执行完后，立刻在数据库里把它关掉 (enable=false)，防止以后每分钟都触发
                        rule.setEnable(false);
                        timerRulesMapper.updateById(rule);
                    }
                }

                if (shouldExecute) {
                    log.info("⏰ 触发定时任务! 大棚: {}, 设备: {}, 动作: {}",
                            rule.getGreenhouseId(), rule.getDevice(), rule.getAction() ? "ON" : "OFF");
                    // 亲自下发指令
                    executeDirectCommand(rule.getGreenhouseId(), rule.getDevice(), rule.getAction());
                }

            } catch (Exception e) {
                log.error("❌ 定时任务解析执行异常, 规则ID: {}, 错误: {}", rule.getTimerId(), e.getMessage());
            }
        }
    }

    /**
     * 💡 照搬联动引擎的“直发”逻辑，完美适配你的单设备
     */
    private void executeDirectCommand(String greenhouseId, String device, Boolean turnOn) {
        DeviceBind actuator = deviceBindMapper.selectOne(
                new LambdaQueryWrapper<DeviceBind>()
                        .eq(DeviceBind::getGreenhouseId, greenhouseId)
                        .last("LIMIT 1") // 不限制类型，直接抓取你大棚下的那个“全能设备”
        );

        if (actuator == null) {
            log.warn("⚠️ 定时任务发送取消：大棚 {} 未绑定任何设备", greenhouseId);
            return;
        }

        String actionStr = turnOn ? "ON" : "OFF";
        String commandName = "Motor".equalsIgnoreCase(device) ? "Agriculture_Control_Motor" : "Agriculture_Control_Light";

        Map<String, Object> paras = new LinkedHashMap<>();
        paras.put("Light", "OFF");
        paras.put("Motor", "OFF");
        if ("Motor".equalsIgnoreCase(device)) paras.put("Motor", actionStr);
        if ("Light".equalsIgnoreCase(device)) paras.put("Light", actionStr);

        Map<String, Object> mqttPayload = new LinkedHashMap<>();
        mqttPayload.put("command_name", commandName);
        mqttPayload.put("paras", paras);

        try {
            mqttPublisher.publishCommand(actuator.getDeviceId(), JSON.toJSONString(mqttPayload));
        } catch (MqttException e) {
            throw new RuntimeException(e);
        }
        log.info("🚀 定时指令 [{}] 已成功发射至设备 [{}]", actionStr, actuator.getDeviceId());
    }
}