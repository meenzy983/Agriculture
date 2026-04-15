package com.greenhouse.mqtt;

import com.greenhouse.service.device.DeviceDataService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.integration.annotation.ServiceActivator;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageHandler;
import org.springframework.messaging.MessagingException;
import org.springframework.stereotype.Component;

@Component
public class MqttSubscriber implements MessageHandler {

    @Autowired
    private DeviceDataService deviceDataService;

    @Override
    @ServiceActivator(inputChannel = "mqttInboundChannel")
    public void handleMessage(Message<?> message) throws MessagingException {
        String topic = message.getHeaders().get("mqtt_receivedTopic").toString();
        String payload = message.getPayload().toString();

        System.out.println("收到MQTT消息! Topic: " + topic + ", Payload: " + payload);

        // 调用 Service 处理数据（解析 JSON 并存入数据库）
        deviceDataService.processReceivedData(topic, payload);
    }
}