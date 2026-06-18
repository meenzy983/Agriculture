package com.greenhouse.common.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.Arrays;
import java.util.List;

/**
 * 统一的 CORS 来源配置提供者，供 WebConfig、NativeWebSocketConfig、StompWebSocketConfig 共用。
 * 从环境变量 CORS_ALLOWED_ORIGINS 读取，逗号分隔，默认允许本地开发地址。
 */
@Component
public class CorsOriginProvider {

    @Value("${cors.allowed-origins:https://localhost:8090,https://127.0.0.1:8090}")
    private String corsAllowedOrigins;

    /**
     * @return 解析后的允许来源模式数组，用于 .setAllowedOriginPatterns()
     */
    public String[] getAllowedOriginPatterns() {
        List<String> origins = Arrays.stream(corsAllowedOrigins.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .toList();

        if (origins.isEmpty()) {
            return new String[]{"https://localhost:8090", "https://127.0.0.1:8090"};
        }
        return origins.toArray(new String[0]);
    }
}
