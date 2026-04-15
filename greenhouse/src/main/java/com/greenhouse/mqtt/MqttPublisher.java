package com.greenhouse.mqtt;

import com.greenhouse.config.MqttProperties;
import com.greenhouse.util.DeviceTopicUtil;
import javax.annotation.PostConstruct;
import javax.annotation.PreDestroy;
import org.eclipse.paho.client.mqttv3.MqttClient;
import org.eclipse.paho.client.mqttv3.MqttConnectOptions;
import org.eclipse.paho.client.mqttv3.MqttException;
import org.eclipse.paho.client.mqttv3.MqttMessage;
import org.eclipse.paho.client.mqttv3.persist.MemoryPersistence;
import org.springframework.stereotype.Component;

@Component
public class MqttPublisher {
    private final MqttProperties mqttProperties;
    private MqttClient mqttClient;

    public MqttPublisher(MqttProperties mqttProperties) {
        this.mqttProperties = mqttProperties;
    }

    @PostConstruct
    public void init() throws MqttException {
        mqttClient = new MqttClient(
                mqttProperties.getBrokerUrl(),
                mqttProperties.getClientId() + "-pub",
                new MemoryPersistence()
        );
        MqttConnectOptions options = new MqttConnectOptions();
        options.setAutomaticReconnect(true);
        options.setCleanSession(true);
        mqttClient.connect(options);
    }

    public void publishCommand(String greenhouseIdOrDeviceName, String payload) throws MqttException {
        if (!mqttClient.isConnected()) {
            mqttClient.reconnect();
        }
        String topic = DeviceTopicUtil.buildCommandTopic(greenhouseIdOrDeviceName);
        MqttMessage message = new MqttMessage(payload.getBytes());
        message.setQos(1);
        mqttClient.publish(topic, message);
    }

    @PreDestroy
    public void destroy() throws MqttException {
        if (mqttClient != null && mqttClient.isConnected()) {
            mqttClient.disconnect();
        }
    }
}
