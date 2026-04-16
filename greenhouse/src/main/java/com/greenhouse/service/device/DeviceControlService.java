package com.greenhouse.service.device;

import com.alibaba.fastjson2.JSONObject;
import com.greenhouse.common.result.Result;
import com.greenhouse.dto.response.DeviceControlResponse;
import com.greenhouse.mqtt.MqttPublisher;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

@Service
public class DeviceControlService {

    @Autowired
    private MqttPublisher mqttPublisher;

    public Result<DeviceControlResponse> sendCommand(String greenhouseId, String device, Boolean turnOn) {
        // 1. 校验设备类型
        if (!"Motor".equalsIgnoreCase(device) && !"Light".equalsIgnoreCase(device)) {
            return Result.error(500, "error: 不支持的设备: " + device);
        }

        // 2. 组装符合硬件协议的 MQTT 消息体
        // 协议格式示例: {"command_name":"Agriculture_Control_Motor","paras":{"Motor":"ON"}}
        JSONObject payload = new JSONObject();
        payload.put("command_name", "Agriculture_Control_" + device);

        JSONObject paras = new JSONObject();
        paras.put(device, turnOn ? "ON" : "OFF");
        payload.put("paras", paras);

        String jsonString = payload.toJSONString();

        // 3. 确定 Topic 并发送 (例如: device/gh_01/command)
        String topic = "device/" + greenhouseId + "/command";
        try {
            mqttPublisher.sendToMqtt(topic, jsonString);
        } catch (Exception e) {
            return Result.error(500, "error: MQTT指令发送失败");
        }

        // 4. 返回成功结果
        DeviceControlResponse response = new DeviceControlResponse(
                greenhouseId, device, turnOn, jsonString
        );
        return Result.success("success", response);
    }
}