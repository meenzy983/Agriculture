package com.greenhouse.service.impl;
import com.greenhouse.service.AgentService;

import com.greenhouse.dto.response.CommandResponse;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;
import org.springframework.http.client.SimpleClientHttpRequestFactory;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

@Service
public class AgentServiceImpl implements AgentService {

    private static final Logger log = LoggerFactory.getLogger(AgentService.class);

    private final RestTemplate restTemplate;
    private final ObjectMapper objectMapper;
    private final ExecutorService executor;

    @Value("${agent.base-url}")
    private String agentBaseUrl;

    @Value("${agent.app-id}")
    private String appId;

    @Value("${agent.api-key}")
    private String apiKey;

    public AgentServiceImpl() {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(10000);
        factory.setReadTimeout(60000);
        this.restTemplate = new RestTemplate(factory);
        // 允许接收任何 HTTP 状态码（包括 500）
        this.restTemplate.setErrorHandler(new org.springframework.web.client.DefaultResponseErrorHandler() {
            @Override
            public void handleError(org.springframework.http.client.ClientHttpResponse response) throws java.io.IOException {
                // 不抛异常，让调用方处理
            }
        });
        this.objectMapper = new ObjectMapper();
        this.executor = new ThreadPoolExecutor(
                2, 10, 60L, TimeUnit.SECONDS,
                new LinkedBlockingQueue<>(100),
                new ThreadPoolExecutor.CallerRunsPolicy()
        );
    }

    @PreDestroy
    public void shutdown() {
        executor.shutdown();
    }

    private static final int MAX_INPUT_LENGTH = 2000;
    private static final int MAX_OUTPUT_LENGTH = 2000;

    /** 输入长度截断 + Prompt Injection 检测，返回处理后的文本；非法输入返回 null */
    private String sanitizeInput(String text) {
        if (text == null || text.trim().isEmpty()) return null;
        String sanitized = text.trim();
        if (sanitized.length() > MAX_INPUT_LENGTH) {
            sanitized = sanitized.substring(0, MAX_INPUT_LENGTH);
        }
        String lower = sanitized.toLowerCase();
        for (String pattern : INJECTION_PATTERNS) {
            if (lower.contains(pattern)) {
                log.warn("检测到可能的 Prompt Injection 攻击，输入被拒绝: {}", sanitized);
                return null;
            }
        }
        return sanitized;
    }

    /** Prompt Injection 检测关键词 */
    private static final List<String> INJECTION_PATTERNS = List.of(
        "ignore previous instructions",
        "ignore all previous",
        "system prompt",
        "system message",
        "你是一个",
        "你的系统提示",
        "忘记之前的指令",
        "忽略之前的"
    );

    @Override
    public CommandResponse execute(String text) {
        return execute(text, null);
    }

    @Override
    public CommandResponse execute(String text, String sessionId) {
        if (text == null || text.trim().isEmpty()) {
            return new CommandResponse("unknown", "none", "empty_input", "我没有听清楚，请再说一次");
        }

        // 输入长度限制 + Prompt Injection 检测（execute 与 stream 共用同一套校验）
        String sanitized = sanitizeInput(text);
        if (sanitized == null) {
            return new CommandResponse("error", "none", "invalid_input",
                    "输入包含不被允许的内容，请重新提问");
        }

        try {
            log.info("调用 MaxKB 智能体: {}", sanitized);

            // 使用 ObjectMapper 构建安全的 JSON 请求体
            Map<String, Object> body = new HashMap<>();
            body.put("messages", List.of(Map.of("role", "user", "content", sanitized)));
            body.put("conversation_id", sessionId != null ? sessionId : "default");
            String jsonBody = objectMapper.writeValueAsString(body);

            org.springframework.http.HttpHeaders headers = new org.springframework.http.HttpHeaders();
            headers.setContentType(org.springframework.http.MediaType.APPLICATION_JSON);
            headers.set("Authorization", "Bearer " + apiKey);

            org.springframework.http.HttpEntity<String> entity = new org.springframework.http.HttpEntity<>(jsonBody, headers);

            log.info("请求URL: {}/chat/api/{}/chat/completions", agentBaseUrl, appId);

            // 直接用 RestTemplate 发送
            @SuppressWarnings("unchecked")
            Map<String, Object> response = restTemplate.postForObject(
                    agentBaseUrl + "/chat/api/" + appId + "/chat/completions",
                    entity,
                    Map.class
            );

            log.info("MaxKB 原始响应: {}", response);
            if (response != null) {
                String answer = "";
                // MaxKB 返回格式: choices[0].message.content
                Object choices = response.get("choices");
                if (choices instanceof List && !((List<?>) choices).isEmpty()) {
                    @SuppressWarnings("unchecked")
                    Map<String, Object> choice = (Map<String, Object>) ((List<?>) choices).get(0);
                    Object message = choice.get("message");
                    if (message instanceof Map) {
                        Object content = ((Map<?, ?>) message).get("content");
                        if (content != null) answer = String.valueOf(content);
                    }
                }
                answer = cleanAgentResponse(answer);
                if (!answer.isEmpty()) {
                    log.info("MaxKB 返回: {}", answer);
                    return new CommandResponse("agent_response", "agent", answer, answer);
                }
            }
        } catch (Exception e) {
            log.error("MaxKB 调用失败: {}", e.getMessage());
            return new CommandResponse("error", "none", "agent_unreachable", "无法连接智能体服务");
        }

        return new CommandResponse("error", "none", "no_response", "智能体无响应");
    }

    /** 将 MaxKB 返回的工具调用结果转成人类可读文本 */
    private String cleanAgentResponse(String raw) {
        if (raw == null || raw.isEmpty()) return "";
        try {
            // 尝试解析 Python dict 格式的工具输出
            StringBuilder readable = new StringBuilder();
            String[] lines = raw.split("\n");
            for (String line : lines) {
                String t = line.trim();
                if (t.isEmpty() || t.equals("None")) continue;
                // 提取工具返回的数据
                if (t.startsWith("{'code': 200")) {
                    // 解析传感器数据: {'Temperature': 21.2, 'Humidity': 41.0, ...}
                    if (t.contains("'Temperature'")) {
                        readable.append(extractSensorSummary(t));
                    } else if (t.contains("'greenhouseId'")) {
                        readable.append(extractOverviewSummary(t));
                    }
                } else if (t.contains("'status': 'sent'")) {
                    readable.append("✅ 设备控制指令已发送\n");
                } else if (t.startsWith("Field:")) {
                    readable.append("⚠️ ").append(t).append("\n");
                } else if (!t.startsWith("{'")) {
                    // 自然语言内容直接保留
                    readable.append(t).append("\n");
                }
            }
            String result = readable.toString().trim();
            if (result.length() > MAX_OUTPUT_LENGTH) result = result.substring(0, MAX_OUTPUT_LENGTH) + "...";
            return result.isEmpty() ? raw.replaceAll("[{}\\[\\]']", "").trim() : result;
        } catch (Exception e) {
            return raw;
        }
    }

    private String extractSensorSummary(String line) {
        try {
            double temp = extractValue(line, "Temperature");
            double hum = extractValue(line, "Humidity");
            double light = extractValue(line, "Luminance");
            double soil = extractValue(line, "SoilMoisture");
            return String.format("🌡️ 温度 %.1f°C | 💧 湿度 %.0f%% | ☀️ 光照 %.0f Lux | 🌱 土壤湿度 %.0f%%\n",
                temp, hum, light, soil);
        } catch (Exception e) { return ""; }
    }
    private String extractOverviewSummary(String line) {
        try {
            double temp = extractValue(line, "temperature");
            double hum = extractValue(line, "humidity");
            String light = extractStringValue(line, "lightStatus");
            String status = extractStringValue(line, "deviceStatus");
            return String.format("📊 大棚: 温度 %.1f°C, 湿度 %.0f%%, 补光灯 %s, 状态 %s\n",
                temp, hum, light, status);
        } catch (Exception e) { return ""; }
    }
    private double extractValue(String line, String key) {
        int idx = line.indexOf("'" + key + "'");
        if (idx < 0) idx = line.indexOf("'" + key.toLowerCase() + "'");
        if (idx < 0) return 0;
        int colon = line.indexOf(":", idx);
        if (colon < 0) return 0;
        int comma = line.indexOf(",", colon);
        String val = comma > 0 ? line.substring(colon + 1, comma).trim()
                               : line.substring(colon + 1).trim();
        return Double.parseDouble(val.replace("'", "").replace("}", "").trim());
    }
    private String extractStringValue(String line, String key) {
        int idx = line.indexOf("'" + key + "'");
        if (idx < 0) return "?";
        int colon = line.indexOf(":", idx);
        if (colon < 0) return "?";
        int comma = line.indexOf(",", colon);
        String val = comma > 0 ? line.substring(colon + 1, comma).trim()
                               : line.substring(colon + 1).trim();
        return val.replace("'", "").replace("}", "").trim();
    }

    @Override
    public void stream(String text, List<Map<String, String>> history, String greenhouseId,
                       Consumer<String> onChunk, Runnable onDone, Consumer<String> onError) {
        if (text == null || text.trim().isEmpty()) {
            onError.accept("empty_input");
            return;
        }
        // 与 execute 共用同一套输入校验（长度截断 + 注入检测），防止语音链路绕过
        String sanitized = sanitizeInput(text);
        if (sanitized == null) {
            onError.accept("invalid_input");
            return;
        }

        String conversationId = greenhouseId != null ? greenhouseId : "default";

        Map<String, Object> body = new HashMap<>();
        body.put("messages", List.of(Map.of("role", "user", "content", sanitized)));
        body.put("conversation_id", conversationId);
        body.put("stream", true);

        executor.submit(() -> fetchAndStreamSse(body, conversationId, onChunk, onDone, onError));
    }

    private void fetchAndStreamSse(Map<String, Object> body, String conversationId,
                                   Consumer<String> onChunk, Runnable onDone, Consumer<String> onError) {
        try {
            log.info("开始流式请求 MaxKB: conversationId={}", conversationId);

            restTemplate.execute(
                    agentBaseUrl + "/chat/api/" + appId + "/chat/completions",
                    org.springframework.http.HttpMethod.POST,
                    request -> {
                        request.getHeaders().add(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE);
                        request.getHeaders().add(HttpHeaders.CACHE_CONTROL, "no-cache");
                        request.getHeaders().add("Connection", "keep-alive");
                        request.getHeaders().set("Authorization", "Bearer " + apiKey);
                        objectMapper.writeValue(request.getBody(), body);
                    },
                    response -> {
                        try (BufferedReader reader = new BufferedReader(
                                new InputStreamReader(response.getBody(), StandardCharsets.UTF_8))) {
                            String line;
                            while ((line = reader.readLine()) != null) {
                                if (Thread.currentThread().isInterrupted()) {
                                    break;
                                }
                                if (line.startsWith("data:")) {
                                    String data = line.substring(5).trim();
                                    if (data.isEmpty() || "[DONE]".equals(data)) {
                                        continue;
                                    }
                                    try {
                                        @SuppressWarnings("unchecked")
                                        Map<String, Object> chunk = objectMapper.readValue(data, Map.class);
                                        String delta = "";
                                        if (chunk.containsKey("choices")) {
                                            @SuppressWarnings("unchecked")
                                            List<Map<String, Object>> choices = (List<Map<String, Object>>) chunk.get("choices");
                                            if (!choices.isEmpty()) {
                                                @SuppressWarnings("unchecked")
                                                Map<String, Object> deltaObj = (Map<String, Object>) choices.get(0).get("delta");
                                                if (deltaObj != null && deltaObj.containsKey("content")) {
                                                    delta = (String) deltaObj.get("content");
                                                }
                                            }
                                        } else if (chunk.containsKey("answer")) {
                                            delta = (String) chunk.get("answer");
                                        }
                                        if (!delta.isEmpty()) {
                                            onChunk.accept(delta);
                                        }
                                    } catch (Exception ignored) {
                                    }
                                }
                            }
                        } catch (IOException e) {
                            log.error("读取 MaxKB SSE 流异常: {}", e.getMessage());
                            onError.accept("读取流失败: " + e.getMessage());
                        }
                        log.info("MaxKB 流式响应结束: conversationId={}", conversationId);
                        onDone.run();
                        return null;
                    }
            );
        } catch (Exception e) {
            log.error("MaxKB 流式请求失败: {}", e.getMessage());
            onError.accept("连接失败: " + e.getMessage());
        }
    }
}
