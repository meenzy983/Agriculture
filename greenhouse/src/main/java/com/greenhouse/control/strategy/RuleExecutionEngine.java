package com.greenhouse.control.strategy;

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
import com.greenhouse.iot.MqttGateway;
import com.greenhouse.dashboard.WebSocketPushService;
import lombok.extern.slf4j.Slf4j;
import org.eclipse.paho.client.mqttv3.MqttException;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Slf4j
@Service
public class RuleExecutionEngine {

    private final WebSocketPushService webSocketPushService;
    private final LinkRulesMapper linkRuleMapper;
    private final LinkLogMapper linkLogMapper;
    private final DeviceBindMapper deviceBindMapper;
    private final MqttGateway mqttGateway;

    // 规则状态追踪：记录每个规则的连续触发次数（时间窗口）和当前设备状态（滞回）
    private final ConcurrentHashMap<String, RuleState> stateMap = new ConcurrentHashMap<>();

    public RuleExecutionEngine(LinkRulesMapper linkRuleMapper,
                               LinkLogMapper linkLogMapper,
                               DeviceBindMapper deviceBindMapper,
                               MqttGateway mqttGateway,
                               WebSocketPushService webSocketPushService) {
        this.linkRuleMapper = linkRuleMapper;
        this.linkLogMapper = linkLogMapper;
        this.deviceBindMapper = deviceBindMapper;
        this.mqttGateway = mqttGateway;
        this.webSocketPushService = webSocketPushService;
    }

    private static class RuleState {
        int consecutiveCount = 0;   // 连续满足次数
        boolean currentDeviceOn = false; // 当前设备状态（滞回用）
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
                RuleState state = stateMap.computeIfAbsent(rule.getLinkageId(), k -> new RuleState());

                if (isConditionMet(condition, sensorData)) {
                    state.consecutiveCount++;
                    int duration = condition.getIntValue("duration"); // 0 或不存在 = 立即触发

                    // 时间窗口：必须连续满足 duration 次才触发
                    if (duration <= 0 || state.consecutiveCount >= duration) {
                        JSONArray actions = JSON.parseArray(rule.getActionsData());
                        for (int i = 0; i < actions.size(); i++) {
                            JSONObject action = actions.getJSONObject(i);
                            String targetDevice = action.getString("device");
                            Boolean turnOn = action.getBoolean("action");

                            // 滞回控制：如果是关闭指令，检查滞回阈值
                            if (!turnOn && condition.containsKey("hysteresis")) {
                                JSONObject hyst = condition.getJSONObject("hysteresis");
                                double offValue = hyst.getDoubleValue("offValue");
                                String indicator = hyst.getString("indicator");
                                if (sensorData.containsKey(indicator) &&
                                    sensorData.getDoubleValue(indicator) > offValue) {
                                    continue; // 尚未低于滞回阈值，不关闭
                                }
                            }
                            if (turnOn) state.currentDeviceOn = true;
                            else state.currentDeviceOn = false;

                            try {
                                executeDirectCommand(greenhouseId, targetDevice, turnOn);
                                saveLog(rule, "success", null);
                            } catch (Exception e) {
                                log.error("❌ 引擎下发指令失败: {}", e.getMessage());
                                saveLog(rule, "failed", e.getMessage());
                            }
                        }
                        state.consecutiveCount = 0; // 触发后重置计数
                    }
                } else {
                    state.consecutiveCount = 0; // 不满足则重置计数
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
                        .eq(DeviceBind::getDeviceType, "actuator")
                        .last("LIMIT 1")
        );

        if (actuator == null) {
            throw new IllegalStateException("大棚未绑定真正的执行器(actuator)");
        }

        // 2. 引擎自己封装合规的 MQTT 报文
        String actionStr = turnOn ? "ON" : "OFF";
        String commandName = switch (device.toLowerCase()) {
            case "motor" -> "Agriculture_Control_Motor";
            case "light" -> "Agriculture_Control_Light";
            case "pump"  -> "Agriculture_Control_Pump";
            case "curtain" -> "Agriculture_Control_Curtain";
            default -> "Agriculture_Control_Light";
        };

        // 只发送当前设备的状态变更，不重置其他设备
        Map<String, Object> paras = new LinkedHashMap<>();
        paras.put(device, actionStr);

        Map<String, Object> mqttPayload = new LinkedHashMap<>();
        mqttPayload.put("command_name", commandName);
        mqttPayload.put("paras", paras);

        // 3. 拿到真正的设备 ID (actuator_gh01) 并直接发射！
        try {
            mqttGateway.publishCommand(actuator.getDeviceId(), JSON.toJSONString(mqttPayload));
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
