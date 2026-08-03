package com.greenhouse.service.impl;
import com.greenhouse.service.AlertNotificationService;

import com.greenhouse.entity.NotificationConfig;
import com.greenhouse.entity.Warning;
import com.greenhouse.mapper.NotificationConfigMapper;
import com.greenhouse.mapper.WarningMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;

@Slf4j
@Service
public class AlertNotificationServiceImpl implements AlertNotificationService {

    @Autowired
    private NotificationConfigMapper notificationConfigMapper;

    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5))
            .build();

    @Async
    @Override
    public void sendAlertNotifications(Warning warning) {
        List<NotificationConfig> configs = notificationConfigMapper.selectList(null);
        for (NotificationConfig config : configs) {
            if (!Boolean.TRUE.equals(config.getEnable())) continue;
            try {
                switch (config.getType()) {
                    case "webhook" -> sendWebhook(config.getTarget(), warning);
                    case "email" -> logEmailNotification(config.getTarget(), warning);
                }
            } catch (Exception e) {
                log.warn("告警通知发送失败: type={}, target={}, error={}", config.getType(), config.getTarget(), e.getMessage());
            }
        }
    }

    private void sendWebhook(String url, Warning warning) {
        try {
            String payload = String.format(
                    "{\"alert\":{\"id\":%d,\"device\":\"%s\",\"content\":\"%s\",\"time\":\"%s\",\"status\":\"%s\"}}",
                    warning.getId(),
                    warning.getDeviceName() != null ? warning.getDeviceName() : "",
                    warning.getContent() != null ? warning.getContent().toString().replace("\"", "'") : "",
                    warning.getTime() != null ? warning.getTime().toString() : "",
                    warning.getStatus() != null ? warning.getStatus() : "active"
            );
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(url))
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(payload))
                    .timeout(Duration.ofSeconds(10))
                    .build();
            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            log.info("Webhook 通知已发送: url={}, status={}", url, response.statusCode());
        } catch (Exception e) {
            log.warn("Webhook 发送失败: {}", e.getMessage());
        }
    }

    private void logEmailNotification(String email, Warning warning) {
        // 邮件发送需要 SMTP 配置，此处记录日志提示
        log.info("邮件通知: to={}, alert=device:{} content:{}", email, warning.getDeviceName(), warning.getContent());
    }
}
