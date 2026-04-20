package com.greenhouse.service.strategy;

import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONArray;
import com.alibaba.fastjson2.JSONObject;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.greenhouse.entity.DeviceBind;
import com.greenhouse.entity.LinkRule;
import com.greenhouse.entity.LinkLog;
import com.greenhouse.mapper.DeviceBindMapper;
import com.greenhouse.mapper.LinkRulesMapper;
import com.greenhouse.mapper.LinkLogMapper;
import com.greenhouse.mqtt.MqttPublisher;
import com.greenhouse.service.WebSocketPushService;
import lombok.extern.slf4j.Slf4j;
import org.eclipse.paho.client.mqttv3.MqttException;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Slf4j
@Service
public class RuleExecutionEngine {

    // 1. 把推送服务注进来
    private final WebSocketPushService webSocketPushService;
    private final LinkRulesMapper linkRuleMapper;
    private final LinkLogMapper linkLogMapper;
    // 💡 引擎自带 Mapper 和 MQTT 发射器，不再求人
    private final DeviceBindMapper deviceBindMapper;
    private final MqttPublisher mqttPublisher;

    public RuleExecutionEngine(LinkRulesMapper linkRuleMapper,
                               LinkLogMapper linkLogMapper,
                               DeviceBindMapper deviceBindMapper,
                               MqttPublisher mqttPublisher,
                               WebSocketPushService webSocketPushService) {
        this.linkRuleMapper = linkRuleMapper;
        this.linkLogMapper = linkLogMapper;
        this.deviceBindMapper = deviceBindMapper;
        this.mqttPublisher = mqttPublisher;
        this.webSocketPushService = webSocketPushService;
    }

    public void evaluateAndExecute(String greenhouseId, JSONObject sensorData) {
        List<LinkRule> rules = linkRuleMapper.selectList(
                new LambdaQueryWrapper<LinkRule>()
                        .eq(LinkRule::getGreenhouseId, greenhouseId)
                        .eq(LinkRule::getEnable, true)
        );

        if (rules == null || rules.isEmpty()) return;

        for (LinkRule rule : rules) {
            try {
                JSONObject condition = JSON.parseObject(rule.getConditionData());
                if (isConditionMet(condition, sensorData)) {
                    log.info("🔗 联动规则触发成功, 引擎准备亲自下发指令. 规则: {}", rule.getDescription());

                    /*// 🚀 【新增】立刻给前端大屏推送警告！
                    String warningMsg = String.format("【警告】大棚 %s 触发联动规则：%s，当前数据：%s",
                            greenhouseId, rule.getDescription(), sensorData.toJSONString());
                    webSocketPushService.pushWarning(greenhouseId, warningMsg);*/
                    JSONArray actions = JSON.parseArray(rule.getActionsData());
                    for (int i = 0; i < actions.size(); i++) {
                        JSONObject action = actions.getJSONObject(i);
                        String targetDevice = action.getString("device"); // 这里拿到的是 "Motor"
                        Boolean turnOn = action.getBoolean("action");

                        try {
                            // 💡 引擎亲自执行转换和下发
                            executeDirectCommand(greenhouseId, targetDevice, turnOn);
                            saveLog(rule, "success", null);
                        } catch (Exception e) {
                            log.error("❌ 引擎下发指令失败: {}", e.getMessage());
                            saveLog(rule, "failed", e.getMessage());
                        }
                    }
                }
            } catch (Exception e) {
                log.error("⚠️ 解析规则异常: {}", e.getMessage());
            }
        }
    }

    /**
     * 引擎专属的指令下发方法：精准定位，直接发射
     */
    private void executeDirectCommand(String greenhouseId, String device, Boolean turnOn) {
        // 1. 无视别人代码的报错，引擎自己去查该大棚真正的“执行器” (actuator)
        DeviceBind actuator = deviceBindMapper.selectOne(
                new LambdaQueryWrapper<DeviceBind>()
                        .eq(DeviceBind::getGreenhouseId, greenhouseId)
                        //.eq(DeviceBind::getDeviceType, "actuator")
                        .last("LIMIT 1")
        );

        if (actuator == null) {
            throw new IllegalStateException("大棚未绑定真正的执行器(actuator)");
        }

        // 2. 引擎自己封装合规的 MQTT 报文
        String actionStr = turnOn ? "ON" : "OFF";
        String commandName = "Motor".equalsIgnoreCase(device) ? "Agriculture_Control_Motor" : "Agriculture_Control_Light";

        Map<String, Object> paras = new LinkedHashMap<>();
        paras.put("Light", "OFF");
        paras.put("Motor", "OFF");
        // 根据规则动态覆盖状态
        if ("Motor".equalsIgnoreCase(device)) paras.put("Motor", actionStr);
        if ("Light".equalsIgnoreCase(device)) paras.put("Light", actionStr);

        Map<String, Object> mqttPayload = new LinkedHashMap<>();
        mqttPayload.put("command_name", commandName);
        mqttPayload.put("paras", paras);

        // 3. 拿到真正的设备 ID (actuator_gh01) 并直接发射！
        try {
            mqttPublisher.publishCommand(actuator.getDeviceId(), JSON.toJSONString(mqttPayload));
        } catch (MqttException e) {
            throw new RuntimeException(e);
        }
        log.info("🚀 引擎已将控制指令 [{}] 直接发送至硬件设备 [{}]", actionStr, actuator.getDeviceId());
    }

    private boolean isConditionMet(JSONObject condition, JSONObject sensorData) {
        String logic = condition.getString("logic");
        JSONArray items = condition.getJSONArray("items");
        if (items == null || items.isEmpty()) return false;
        boolean isAnd = "AND".equalsIgnoreCase(logic);

        for (int i = 0; i < items.size(); i++) {
            JSONObject item = items.getJSONObject(i);
            String indicator = item.getString("indicator");
            String operator = item.getString("operator");
            double threshold = item.getDoubleValue("value");

            if (!sensorData.containsKey(indicator)) {
                if (isAnd) return false;
                continue;
            }

            double actualValue = sensorData.getDoubleValue(indicator);
            boolean itemMet = evaluateOperator(actualValue, operator, threshold);

            if (isAnd && !itemMet) return false;
            if (!isAnd && itemMet) return true;
        }
        return isAnd;
    }

    private boolean evaluateOperator(double actual, String operator, double threshold) {
        switch (operator) {
            case ">": return actual > threshold;
            case "<": return actual < threshold;
            case ">=": return actual >= threshold;
            case "<=": return actual <= threshold;
            case "==":
            case "=": return actual == threshold;
            default: return false;
        }
    }

    private void saveLog(LinkRule rule, String status, String errorMsg) {
        LinkLog log = new LinkLog();
        log.setLinkageId(rule.getLinkageId());
        log.setGreenhouseId(rule.getGreenhouseId());
        log.setTriggerTime(LocalDateTime.now());
        log.setTriggerConditions(rule.getConditionData());
        log.setExecAction(rule.getActionsData());
        log.setStatus(status);
        log.setErrorMsg(errorMsg);
        linkLogMapper.insert(log);
    }
}
