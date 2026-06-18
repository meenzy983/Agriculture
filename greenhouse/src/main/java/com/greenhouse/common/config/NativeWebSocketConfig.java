package com.greenhouse.common.config;

import com.greenhouse.dashboard.SensorWebSocketHandler;
import com.greenhouse.dashboard.VoiceWebSocketHandler;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Configuration;
import org.springframework.messaging.simp.config.MessageBrokerRegistry;
import org.springframework.web.socket.config.annotation.EnableWebSocket;
import org.springframework.web.socket.config.annotation.EnableWebSocketMessageBroker;
import org.springframework.web.socket.config.annotation.WebSocketConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistry;
import org.springframework.web.socket.config.annotation.StompEndpointRegistry;
import org.springframework.web.socket.config.annotation.WebSocketMessageBrokerConfigurer;

@Configuration
@EnableWebSocket
public class NativeWebSocketConfig implements WebSocketConfigurer {

    @Autowired
    private SensorWebSocketHandler sensorWebSocketHandler;

    @Autowired
    private VoiceWebSocketHandler voiceWebSocketHandler;

    @Autowired
    private CorsOriginProvider corsOriginProvider;

    @Override
    public void registerWebSocketHandlers(WebSocketHandlerRegistry registry) {
        String[] allowedOrigins = corsOriginProvider.getAllowedOriginPatterns();

        registry.addHandler(sensorWebSocketHandler, "/ws/sensor")
                .setAllowedOriginPatterns(allowedOrigins);

        registry.addHandler(voiceWebSocketHandler, "/ws/voice")
                .setAllowedOriginPatterns(allowedOrigins);
    }
}

@Configuration
@EnableWebSocketMessageBroker
class StompWebSocketConfig implements WebSocketMessageBrokerConfigurer {

    @Autowired
    private CorsOriginProvider corsOriginProvider;

    @Override
    public void registerStompEndpoints(StompEndpointRegistry registry) {
        String[] allowedOrigins = corsOriginProvider.getAllowedOriginPatterns();

        registry.addEndpoint("/ws-api")
                .setAllowedOriginPatterns(allowedOrigins)
                .withSockJS();
    }

    @Override
    public void configureMessageBroker(MessageBrokerRegistry registry) {
        registry.enableSimpleBroker("/topic");
        registry.setApplicationDestinationPrefixes("/app");
    }
}
