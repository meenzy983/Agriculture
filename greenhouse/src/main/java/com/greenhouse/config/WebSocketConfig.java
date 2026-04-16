package com.greenhouse.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.messaging.simp.config.MessageBrokerRegistry;
import org.springframework.web.socket.config.annotation.EnableWebSocketMessageBroker;
import org.springframework.web.socket.config.annotation.StompEndpointRegistry;
import org.springframework.web.socket.config.annotation.WebSocketMessageBrokerConfigurer;

@Configuration
@EnableWebSocketMessageBroker // 💡 核心注解：开启 WebSocket 消息代理机制
public class WebSocketConfig implements WebSocketMessageBrokerConfigurer {

    @Override
    public void registerStompEndpoints(StompEndpointRegistry registry) {
        // 定义前端连接 WebSocket 的端点地址，比如 ws://localhost:8080/ws-api
        // 允许跨域，并支持 SockJS 降级
        registry.addEndpoint("/ws-api").setAllowedOriginPatterns("*").withSockJS();
    }

    @Override
    public void configureMessageBroker(MessageBrokerRegistry registry) {
        // 开启一个基于内存的简单消息代理，前缀是 "/topic"（和咱们 Service 里写的一致）
        registry.enableSimpleBroker("/topic");
        // 客户端发消息给服务端的路由前缀（配置上备用）
        registry.setApplicationDestinationPrefixes("/app");
    }
}