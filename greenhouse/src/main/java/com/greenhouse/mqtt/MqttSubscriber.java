package com.greenhouse.mqtt;

import com.greenhouse.config.MqttProperties;
import com.greenhouse.service.DeviceDataIngestService;
import javax.annotation.PostConstruct;
import javax.annotation.PreDestroy;
import org.eclipse.paho.client.mqttv3.IMqttDeliveryToken;
import org.eclipse.paho.client.mqttv3.MqttCallback;
import org.eclipse.paho.client.mqttv3.MqttClient;
import org.eclipse.paho.client.mqttv3.MqttConnectOptions;
import org.eclipse.paho.client.mqttv3.MqttException;
import org.eclipse.paho.client.mqttv3.MqttMessage;
import org.eclipse.paho.client.mqttv3.persist.MemoryPersistence;
import org.springframework.stereotype.Component;

@Component
public class MqttSubscriber {
    private final MqttProperties mqttProperties;
    private final DeviceDataIngestService deviceDataIngestService;
    private MqttClient mqttClient;

    public MqttSubscriber(MqttProperties mqttProperties, DeviceDataIngestService deviceDataIngestService) {
        this.mqttProperties = mqttProperties;
        this.deviceDataIngestService = deviceDataIngestService;
    }

    @PostConstruct
    public void subscribe() throws MqttException {
        mqttClient = new MqttClient(
                mqttProperties.getBrokerUrl(),
                mqttProperties.getClientId() + "-sub",
                new MemoryPersistence()
        );
        mqttClient.setCallback(new MqttCallback() {
            @Override
            public void connectionLost(Throwable cause) {
                // Paho会按自动重连策略恢复
            }

            @Override
            public void messageArrived(String topic, MqttMessage message) {
                String payload = new String(message.getPayload());
                deviceDataIngestService.ingest(topic, payload);
            }

            @Override
            public void deliveryComplete(IMqttDeliveryToken token) {
            }
        });

        MqttConnectOptions options = new MqttConnectOptions();
        options.setAutomaticReconnect(true);
        options.setCleanSession(true);
        mqttClient.connect(options);
        mqttClient.subscribe(mqttProperties.getTopics().getData(), 1);
    }

    @PreDestroy
    public void destroy() throws MqttException {
        if (mqttClient != null && mqttClient.isConnected()) {
            mqttClient.disconnect();
        }
    }
}
