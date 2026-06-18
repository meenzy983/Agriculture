package com.greenhouse.control;

import com.alibaba.fastjson2.JSON;
import com.greenhouse.iot.MqttGateway;
import java.util.LinkedHashMap;
import java.util.Map;

import com.greenhouse.dashboard.DeviceBindService;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

@Service
public class DeviceCommandService {
    private final MqttGateway mqttGateway;
    private final DeviceBindService deviceBindService;

    public DeviceCommandService(MqttGateway mqttGateway, DeviceBindService deviceBindingService) {
        this.mqttGateway = mqttGateway;
        this.deviceBindService = deviceBindingService;
    }

    public Map<String, Object> buildAndSendCommand(String greenhouseId, String device, Boolean turnOn) {
        if (!StringUtils.hasText(greenhouseId)) {
            throw new IllegalArgumentException("error: 无效的大棚ID");
        }
        if (turnOn == null) {
            throw new IllegalArgumentException("error: turnOn 参数必填");
        }

        String normalizedDevice = normalizeDevice(device);
        if (normalizedDevice == null) {
            throw new IllegalArgumentException("error: 不支持的设备: " + device);
        }

        String action = Boolean.TRUE.equals(turnOn) ? "ON" : "OFF";
        String commandName = buildCommandName(normalizedDevice);

        Map<String, Object> paras = new LinkedHashMap<>();
        paras.put(normalizedDevice, action);

        Map<String, Object> mqttPayload = new LinkedHashMap<>();
        mqttPayload.put("command_name", commandName);
        mqttPayload.put("paras", paras);
        String mqttPayloadText = JSON.toJSONString(mqttPayload);
        String deviceName = deviceBindService.resolveDeviceName(greenhouseId);
        try {
            mqttGateway.publishCommand(deviceName, mqttPayloadText);
        } catch (Exception e) {
            throw new IllegalStateException("error: MQTT下发失败 - " + e.getMessage());
        }

        Map<String, Object> response = new LinkedHashMap<>();
        response.put("greenhouseId", greenhouseId);
        response.put("device", normalizedDevice);
        response.put("turnOn", turnOn);
        response.put("deviceName", deviceName);
        response.put("mqtt_response", mqttPayloadText);
        response.put("status", "sent");
        return response;
    }

    private String normalizeDevice(String device) {
        if (!StringUtils.hasText(device)) {
            return null;
        }
        if ("Motor".equalsIgnoreCase(device)) {
            return "Motor";
        }
        if ("Light".equalsIgnoreCase(device)) {
            return "Light";
        }
        if ("Pump".equalsIgnoreCase(device)) {
            return "Pump";
        }
        if ("Curtain".equalsIgnoreCase(device)) {
            return "Curtain";
        }
        return null;
    }

    private String buildCommandName(String normalizedDevice) {
        return switch (normalizedDevice) {
            case "Motor" -> "Agriculture_Control_Motor";
            case "Light" -> "Agriculture_Control_Light";
            case "Pump"  -> "Agriculture_Control_Pump";
            case "Curtain" -> "Agriculture_Control_Curtain";
            default -> "Agriculture_Control_Light";
        };
    }
}
