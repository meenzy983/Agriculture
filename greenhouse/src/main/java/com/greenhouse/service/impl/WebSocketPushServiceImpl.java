package com.greenhouse.service.impl;
import com.greenhouse.service.WebSocketPushService;

import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;

@Service
public class WebSocketPushServiceImpl implements WebSocketPushService {

    // Spring 提供的消息模板，专干推送的活
    private final SimpMessagingTemplate messagingTemplate;

    public WebSocketPushServiceImpl(SimpMessagingTemplate messagingTemplate) {
        this.messagingTemplate = messagingTemplate;
    }

    /**
     * 推送告警到特定大棚的频道
     */
    @Override
    public void pushWarning(String greenhouseId, String message) {
        // 前端只需要订阅 "/topic/warnings/" + greenhouseId 就能收到
        messagingTemplate.convertAndSend("/topic/warnings/" + greenhouseId, message);
    }
}
