package com.greenhouse.dashboard;

import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONObject;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;

import java.io.IOException;
import java.time.Instant;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

@Component
@Slf4j
public class SensorWebSocketHandler extends TextWebSocketHandler {

    private static final Map<String, Set<WebSocketSession>> greenhouseSessions = new ConcurrentHashMap<>();

    @Override
    public void afterConnectionEstablished(WebSocketSession session) {
        log.info("WebSocket连接建立: sessionId={}", session.getId());
    }

    @Override
    protected void handleTextMessage(WebSocketSession session, TextMessage message) {
        try {
            String payload = message.getPayload();
            JSONObject jsonObject = JSON.parseObject(payload);
            String type = jsonObject.getString("type");

            if ("ping".equals(type)) {
                session.sendMessage(new TextMessage("{\"type\":\"pong\"}"));
                return;
            }

            if ("subscribe".equals(type)) {
                String greenhouseId = jsonObject.getString("greenhouseId");
                if (!StringUtils.hasText(greenhouseId)) {
                    sendError(session, "无效的大棚ID");
                    return;
                }
                subscribe(session, greenhouseId);
                return;
            }

            if ("unsubscribe".equals(type)) {
                String greenhouseId = jsonObject.getString("greenhouseId");
                if (!StringUtils.hasText(greenhouseId)) {
                    sendError(session, "无效的大棚ID");
                    return;
                }
                unsubscribe(session, greenhouseId);
                return;
            }

            sendError(session, "不支持的消息类型");
        } catch (Exception e) {
            log.error("处理WebSocket消息失败: {}", e.getMessage());
            sendError(session, "消息处理失败");
        }
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
        log.info("WebSocket连接关闭: sessionId={}", session.getId());
        for (Map.Entry<String, Set<WebSocketSession>> entry : greenhouseSessions.entrySet()) {
            entry.getValue().remove(session);
        }
    }

    @Override
    public void handleTransportError(WebSocketSession session, Throwable exception) {
        log.error("WebSocket传输错误: sessionId={}, error={}", session.getId(), exception.getMessage());
        afterConnectionClosed(session, CloseStatus.SERVER_ERROR);
    }

    private void subscribe(WebSocketSession session, String greenhouseId) {
        Set<WebSocketSession> sessions = greenhouseSessions.computeIfAbsent(greenhouseId, k -> ConcurrentHashMap.newKeySet());
        sessions.add(session);
        log.info("Session {} 订阅了大棚 {}", session.getId(), greenhouseId);

        JSONObject response = new JSONObject();
        response.put("type", "subscribed");
        response.put("greenhouseId", greenhouseId);
        response.put("message", "订阅成功");
        sendText(session, response.toJSONString());
    }

    private void unsubscribe(WebSocketSession session, String greenhouseId) {
        Set<WebSocketSession> sessions = greenhouseSessions.get(greenhouseId);
        if (sessions != null) {
            sessions.remove(session);
            log.info("Session {} 取消订阅了大棚 {}", session.getId(), greenhouseId);
        }

        JSONObject response = new JSONObject();
        response.put("type", "unsubscribed");
        response.put("greenhouseId", greenhouseId);
        response.put("message", "取消订阅成功");
        sendText(session, response.toJSONString());
    }

    private void sendError(WebSocketSession session, String errorMessage) {
        try {
            JSONObject error = new JSONObject();
            error.put("type", "error");
            error.put("message", errorMessage);
            session.sendMessage(new TextMessage(error.toJSONString()));
        } catch (IOException e) {
            log.error("发送错误消息失败: {}", e.getMessage());
        }
    }

    private static String boolToStatus(Object val) {
        if (val instanceof Boolean) return (Boolean) val ? "ON" : "OFF";
        if (val instanceof String) return "ON".equalsIgnoreCase((String) val) ? "ON" : "OFF";
        if (val instanceof Number) return ((Number) val).intValue() == 1 ? "ON" : "OFF";
        return "OFF";
    }

    private void sendText(WebSocketSession session, String text) {
        try {
            if (session.isOpen()) {
                session.sendMessage(new TextMessage(text));
            }
        } catch (IOException e) {
            log.error("发送WebSocket消息失败: sessionId={}, error={}", session.getId(), e.getMessage());
        }
    }

    /**
     * 推送传感器数据到指定大棚的所有订阅者
     * 由 DeviceDataIngestService 在接收到新数据时调用
     */
    public static void pushSensorData(String greenhouseId, String payload) {
        Set<WebSocketSession> sessions = greenhouseSessions.get(greenhouseId);
        if (sessions == null || sessions.isEmpty()) {
            return;
        }

        try {
            JSONObject jsonObject = JSON.parseObject(payload);
            JSONObject sensors = jsonObject.getJSONObject("sensors");
            JSONObject actuators = jsonObject.getJSONObject("actuators");

            JSONObject sensorData = new JSONObject();
            // 统一格式：sensors + actuators 嵌套结构
            if (sensors != null) {
                sensorData.put("Temperature", sensors.get("temperature"));
                sensorData.put("Humidity", sensors.get("humidity"));
                sensorData.put("Luminance", sensors.get("light"));
                sensorData.put("SoilMoisture", sensors.get("soil_moisture"));
            }
            if (actuators != null) {
                sensorData.put("LightStatus", boolToStatus(actuators.get("light")));
                sensorData.put("MotorStatus", boolToStatus(actuators.get("fan")));
                sensorData.put("PumpStatus", boolToStatus(actuators.get("pump")));
                sensorData.put("CurtainStatus", boolToStatus(actuators.get("curtain")));
            }
            sensorData.put("device_id", jsonObject.get("device_id"));
            sensorData.put("timestamp", Instant.now().toString());

            JSONObject pushMessage = new JSONObject();
            pushMessage.put("type", "sensor_data");
            pushMessage.put("data", sensorData);

            String message = pushMessage.toJSONString();
            for (WebSocketSession session : sessions) {
                if (session.isOpen()) {
                    try {
                        session.sendMessage(new TextMessage(message));
                    } catch (IOException e) {
                        log.error("推送数据到session {} 失败: {}", session.getId(), e.getMessage());
                    }
                }
            }
        } catch (Exception e) {
            log.error("构建推送消息失败: {}", e.getMessage());
        }
    }
}
