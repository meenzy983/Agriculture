package com.greenhouse.service.impl;
import com.greenhouse.service.DeviceCommandService;

import com.alibaba.fastjson2.JSON;
import com.greenhouse.mqtt.MqttGateway;
import java.util.LinkedHashMap;
import java.util.Map;

import com.greenhouse.service.DeviceBindService;
import com.greenhouse.util.DeviceTopicUtil;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

@Service
public class DeviceCommandServiceImpl implements DeviceCommandService {
    private final MqttGateway mqttGateway;
    private final DeviceBindService deviceBindService;

    public DeviceCommandServiceImpl(MqttGateway mqttGateway, DeviceBindService deviceBindingService) {
        this.mqttGateway = mqttGateway;
        this.deviceBindService = deviceBindingService;
    }

    @Override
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
        return DeviceTopicUtil.buildCommandName(normalizedDevice);
    }
}
