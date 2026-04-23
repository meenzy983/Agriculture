package com.greenhouse.vosk.service;

import com.greenhouse.vosk.dto.response.CommandResponse;
import com.fasterxml.jackson.databind.ObjectMapper;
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
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;

@Service
public class AgentService {

    private static final Logger log = LoggerFactory.getLogger(AgentService.class);

    private final RestTemplate restTemplate;
    private final ObjectMapper objectMapper;
    private final ExecutorService executor;

    @Value("${agent.base-url}")
    private String agentBaseUrl;

    public AgentService() {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(10000);
        factory.setReadTimeout(60000);
        this.restTemplate = new RestTemplate(factory);
        this.objectMapper = new ObjectMapper();
        this.executor = Executors.newCachedThreadPool();
    }

    public CommandResponse execute(String text) {
        return execute(text, null);
    }

    public CommandResponse execute(String text, String sessionId) {
        if (text == null || text.trim().isEmpty()) {
            return new CommandResponse("unknown", "none", "empty_input", "我没有听清楚，请再说一次");
        }

        try {
            log.info("调用智能体: {}", text);

            @SuppressWarnings("unchecked")
            Map<String, String> response = restTemplate.postForObject(
                    agentBaseUrl + "/api/agent/execute",
                    Map.of(
                            "text", text.trim(),
                            "sessionId", sessionId != null ? sessionId : "default"
                    ),
                    Map.class
            );

            if (response != null) {
                String action = response.getOrDefault("action", "unknown");
                String result = response.getOrDefault("result", "");
                String speakText = response.getOrDefault("speakText", response.getOrDefault("text", "指令已执行"));
                log.info("智能体返回: action={}, result={}, speakText={}", action, result, speakText);
                return new CommandResponse(action, "agent", result, speakText);
            }
        } catch (Exception e) {
            log.error("智能体调用失败: {}", e.getMessage());
            return new CommandResponse("error", "none", "agent_unreachable", "无法连接智能体服务");
        }

        return new CommandResponse("error", "none", "no_response", "智能体无响应");
    }

    /**
     * 流式调用智能体，逐块回调文本增量。
     *
     * @param text        用户消息
     * @param history     对话历史，格式 List&lt;Map&lt;String, String&gt;&gt;，每项包含 role 和 content
     * @param greenhouseId 大棚 ID，默认 "gh_01"
     * @param onChunk     每收到一个文本增量时的回调
     * @param onDone      流结束时调用
     * @param onError     出错时调用
     */
    public void stream(String text, List<Map<String, String>> history, String greenhouseId,
                       Consumer<String> onChunk, Runnable onDone, Consumer<String> onError) {
        if (text == null || text.trim().isEmpty()) {
            onError.accept("empty_input");
            return;
        }

        String sessionId = greenhouseId != null ? greenhouseId : "gh_01";
        List<Map<String, String>> safeHistory = history != null ? new ArrayList<>(history) : new ArrayList<>();

        Map<String, Object> body = Map.of(
                "message", text.trim(),
                "history", safeHistory,
                "greenhouseId", sessionId
        );

        executor.submit(() -> fetchAndStreamSse(body, sessionId, onChunk, onDone, onError));
    }

    private void fetchAndStreamSse(Map<String, Object> body, String sessionId,
                                   Consumer<String> onChunk, Runnable onDone, Consumer<String> onError) {
        try {
            log.info("开始流式请求智能体: sessionId={}", sessionId);

            restTemplate.execute(
                    agentBaseUrl + "/api/chat/stream",
                    org.springframework.http.HttpMethod.POST,
                    request -> {
                        request.getHeaders().add(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE);
                        request.getHeaders().add(HttpHeaders.ACCEPT, "text/event-stream");
                        request.getHeaders().add(HttpHeaders.CACHE_CONTROL, "no-cache");
                        request.getHeaders().add("Connection", "keep-alive");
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
                                    if (data.startsWith("[error]")) {
                                        log.error("智能体流错误: sessionId={}, {}", sessionId, data);
                                        onError.accept(data);
                                        return null;
                                    }
                                    onChunk.accept(data);
                                }
                            }
                        } catch (IOException e) {
                            log.error("读取下游SSE流异常: sessionId={}", sessionId, e);
                            onError.accept("读取流失败: " + e.getMessage());
                        }
                        log.info("流式响应结束: sessionId={}", sessionId);
                        onDone.run();
                        return null;
                    }
            );
        } catch (Exception e) {
            log.error("流式请求失败: sessionId={}", sessionId, e);
            onError.accept("连接失败: " + e.getMessage());
        }
    }
}
