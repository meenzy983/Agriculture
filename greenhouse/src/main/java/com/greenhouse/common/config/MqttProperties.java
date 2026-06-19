package com.greenhouse.common.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Data
@Component
@ConfigurationProperties(prefix = "mqtt")
public class MqttProperties {
    private String brokerUrl;
    private String username;
    private String password;
    private String clientId;
    private Topics topics = new Topics();

    @Data
    public static class Topics {
        private String data = "greenhouse/+/data";
        private String control = "device/command";
    }
}
