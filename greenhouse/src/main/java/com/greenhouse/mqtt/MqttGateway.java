package com.greenhouse.mqtt;

import com.greenhouse.config.MqttProperties;
import com.greenhouse.service.DeviceDataIngestService;
import com.greenhouse.util.DeviceTopicUtil;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import lombok.extern.slf4j.Slf4j;
import org.eclipse.paho.client.mqttv3.*;
import org.eclipse.paho.client.mqttv3.persist.MemoryPersistence;
import org.springframework.context.annotation.Lazy;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * 统一 MQTT 网关：订阅传感器数据 + 发布设备控制指令。
 * 合并原 MqttSubscriber + MqttPublisher，避免多 Paho 客户端资源竞争。
 */
@Slf4j
@Component
public class MqttGateway {
    private final MqttProperties props;
    private final DeviceDataIngestService ingestService;
    private MqttAsyncClient client;
    private final AtomicBoolean connected = new AtomicBoolean(false);

    public MqttGateway(MqttProperties props, @Lazy DeviceDataIngestService ingestService) {
        this.props = props;
        this.ingestService = ingestService;
    }

    @PostConstruct
    void start() { doConnect(); }

    private void doConnect() {
        try {
            if (client != null) { try { client.close(); } catch (Exception ignored) {} }
            client = new MqttAsyncClient(props.getBrokerUrl(), props.getClientId(), new MemoryPersistence());
            MqttConnectOptions opts = new MqttConnectOptions();
            opts.setCleanSession(true);
            opts.setConnectionTimeout(10);
            opts.setKeepAliveInterval(60);
            String u = props.getUsername();
            if (u != null && !u.isEmpty()) {
                opts.setUserName(u);
                opts.setPassword(props.getPassword() != null ? props.getPassword().toCharArray() : new char[0]);
            }
            client.setCallback(new MqttCallback() {
                public void connectionLost(Throwable cause) { connected.set(false); }
                public void messageArrived(String topic, MqttMessage msg) throws Exception {
                    ingestService.ingest(topic, new String(msg.getPayload()));
                }
                public void deliveryComplete(IMqttDeliveryToken token) {}
            });
            client.connect(opts, null, new IMqttActionListener() {
                public void onSuccess(IMqttToken token) {
                    try {
                        client.subscribe(props.getTopics().getData(), 1);
                        connected.set(true);
                        log.info("[MQTT] ready: {}", props.getBrokerUrl());
                    } catch (MqttException e) { connected.set(false); }
                }
                public void onFailure(IMqttToken token, Throwable e) { connected.set(false); }
            });
        } catch (MqttException e) { connected.set(false); }
    }

    @Scheduled(fixedDelay = 30_000, initialDelay = 30_000)
    void healthCheck() {
        if (!connected.get() || client == null || !client.isConnected()) {
            connected.set(false);
            doConnect();
        }
    }

    /** 发布设备控制指令 */
    public void publishCommand(String greenhouseIdOrDeviceName, String payload) throws MqttException {
        if (client == null || !client.isConnected()) {
            // 不再静默丢弃：让调用方感知下发失败（返回 5xx / 记录日志）
            throw new MqttException(MqttException.REASON_CODE_CLIENT_NOT_CONNECTED);
        }
        String topic = DeviceTopicUtil.buildCommandTopic(greenhouseIdOrDeviceName);
        MqttMessage msg = new MqttMessage(payload.getBytes(StandardCharsets.UTF_8));
        msg.setQos(1);
        client.publish(topic, msg);
    }

    @PreDestroy
    void stop() {
        connected.set(false);
        try { if (client != null) client.disconnect().waitForCompletion(3000); } catch (Exception ignored) {}
        try { if (client != null) client.close(); } catch (Exception ignored) {}
    }
}
