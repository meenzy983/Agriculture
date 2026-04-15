package com.greenhouse.mqtt;

import org.springframework.integration.annotation.MessagingGateway;
import org.springframework.integration.mqtt.support.MqttHeaders;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.stereotype.Component;

@Component
@MessagingGateway(defaultRequestChannel = "mqttOutboundChannel")
public interface MqttPublisher {

    // 发送消息到指定 Topic
    void sendToMqtt(@Header(MqttHeaders.TOPIC) String topic, String payload);

    // 发送消息到指定 Topic 并指定 QoS
    void sendToMqtt(@Header(MqttHeaders.TOPIC) String topic, @Header(MqttHeaders.QOS) int qos, String payload);
}