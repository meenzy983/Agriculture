package com.greenhouse.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.greenhouse.dto.response.CommandResponse;
import com.greenhouse.dto.response.GreenhouseOverviewResponse;
import com.greenhouse.entity.Warning;
import com.greenhouse.mapper.WarningMapper;
import com.greenhouse.service.AgentService;
import com.greenhouse.service.DeviceCommandService;
import com.greenhouse.service.GreenhouseOverviewService;
import com.greenhouse.service.SensorService;
import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.client.DefaultResponseErrorHandler;
import org.springframework.web.client.RestTemplate;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 轻量级内置 AI 智能体服务（替代原 2.5GB+ 的 MaxKB + PostgreSQL 容器）。
 * <p>
 * 1. 直连 OpenAI 兼容大模型接口（DeepSeek / 通义千问 / Moonshot / OpenAI 等），支持流式 SSE 与原生 Function Calling；
 * 2. 工具调用直接在 JVM 进程内调用业务 Service（查大棚、查传感器、控设备、查告警），零网络绕行、毫秒级响应；
 * 3. 当未配置大模型 API Key 或处于离线演示环境时，自动降级为内置农艺环控语义引擎，依然可真实查数据、控设备。
 */
@Service
public class AgentServiceImpl implements AgentService {

    private static final Logger log = LoggerFactory.getLogger(AgentService.class);

    private static final int MAX_INPUT_LENGTH = 2000;
    private static final int MAX_OUTPUT_LENGTH = 2500;
    private static final int MAX_SESSIONS = 50;
    private static final int MAX_HISTORY_MESSAGES = 8;

    private static final String SYSTEM_PROMPT =
            "你是「智慧温室精密环控助手」。你可以直接调用系统工具查询大棚总览、实时传感器读数、活跃告警，并远程控制补光灯(Light)、通风风扇(Motor)、灌溉水泵(Pump)、遮阳帘(Curtain)。" +
            "回答要求：简洁、专业、准确，优先给出关键数据结论或操作确认，必要时补充简短农艺环控建议。";

    private static final List<String> INJECTION_PATTERNS = List.of(
            "ignore previous instructions",
            "ignore all previous",
            "system prompt",
            "system message",
            "你的系统提示",
            "忘记之前的指令",
            "忽略之前的"
    );

    private static final Pattern GH_ID_PATTERN = Pattern.compile("(gh_\\d+|gg_\\d+)", Pattern.CASE_INSENSITIVE);
    private static final Pattern GH_NUM_PATTERN = Pattern.compile("(\\d+)\\s*号(?:大棚|温室|舱)?");

    private final RestTemplate restTemplate;
    private final ObjectMapper objectMapper = new ObjectMapper();
    private final ExecutorService executor;

    private final GreenhouseOverviewService overviewService;
    private final SensorService sensorService;
    private final DeviceCommandService deviceCommandService;
    private final WarningMapper warningMapper;

    /** 有界 LRU 会话上下文，极低内存占用 */
    private final Map<String, List<Map<String, Object>>> sessionHistory = Collections.synchronizedMap(
            new LinkedHashMap<>(32, 0.75f, true) {
                @Override
                protected boolean removeEldestEntry(Map.Entry<String, List<Map<String, Object>>> eldest) {
                    return size() > MAX_SESSIONS;
                }
            }
    );

    @Value("${agent.api-url:${agent.base-url:https://api.deepseek.com/v1}}")
    private String apiUrl;

    @Value("${agent.api-key:}")
    private String apiKey;

    @Value("${agent.model:deepseek-chat}")
    private String model;

    @Autowired
    public AgentServiceImpl(GreenhouseOverviewService overviewService,
                            SensorService sensorService,
                            DeviceCommandService deviceCommandService,
                            WarningMapper warningMapper) {
        this.overviewService = overviewService;
        this.sensorService = sensorService;
        this.deviceCommandService = deviceCommandService;
        this.warningMapper = warningMapper;

        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(8000);
        factory.setReadTimeout(45000);
        this.restTemplate = new RestTemplate(factory);
        this.restTemplate.setErrorHandler(new DefaultResponseErrorHandler() {
            @Override
            public void handleError(org.springframework.http.client.ClientHttpResponse response) {
                // 由调用方检查状态码与响应体
            }
        });
        this.executor = new ThreadPoolExecutor(
                1, 3, 60L, TimeUnit.SECONDS,
                new LinkedBlockingQueue<>(32),
                r -> {
                    Thread t = new Thread(r, "agent-llm-worker");
                    t.setDaemon(true);
                    return t;
                },
                new ThreadPoolExecutor.CallerRunsPolicy()
        );
    }

    @PreDestroy
    public void shutdown() {
        executor.shutdown();
    }

    private String sanitizeInput(String text) {
        if (text == null || text.trim().isEmpty()) return null;
        String sanitized = text.trim();
        if (sanitized.length() > MAX_INPUT_LENGTH) {
            sanitized = sanitized.substring(0, MAX_INPUT_LENGTH);
        }
        String lower = sanitized.toLowerCase();
        for (String pattern : INJECTION_PATTERNS) {
            if (lower.contains(pattern)) {
                log.warn("检测到潜在 Prompt Injection，输入已拦截: {}", sanitized);
                return null;
            }
        }
        return sanitized;
    }

    private boolean isLlmConfigured() {
        if (!StringUtils.hasText(apiKey)) return false;
        String trimmed = apiKey.trim();
        return !trimmed.equals("your_api_key")
                && !trimmed.equals("change_me")
                && !trimmed.startsWith("application-");
    }

    private String buildCompletionsEndpoint() {
        String base = apiUrl != null ? apiUrl.trim() : "https://api.deepseek.com/v1";
        while (base.endsWith("/")) {
            base = base.substring(0, base.length() - 1);
        }
        if (base.endsWith("/chat/completions")) {
            return base;
        }
        return base + "/chat/completions";
    }

    @Override
    public CommandResponse execute(String text) {
        return execute(text, null);
    }

    @Override
    public CommandResponse execute(String text, String sessionId) {
        if (text == null || text.trim().isEmpty()) {
            return new CommandResponse("unknown", "none", "empty_input", "我没有听清楚，请再说一次。");
        }
        String sanitized = sanitizeInput(text);
        if (sanitized == null) {
            return new CommandResponse("error", "none", "invalid_input", "输入包含受限指令，请换个方式提问。");
        }

        String sid = StringUtils.hasText(sessionId) ? sessionId : "default";
        if (isLlmConfigured()) {
            try {
                String reply = callLlmWithTools(sanitized, sid);
                if (StringUtils.hasText(reply)) {
                    return new CommandResponse("agent_response", "agent", reply, reply);
                }
            } catch (Exception e) {
                log.warn("大模型接口调用异常，自动切换本地环控引擎兜底: {}", e.getMessage());
            }
        }

        return executeLocalIntent(sanitized);
    }

    @Override
    public void stream(String text, List<Map<String, String>> history, String greenhouseId,
                       Consumer<String> onChunk, Runnable onDone, Consumer<String> onError) {
        if (text == null || text.trim().isEmpty()) {
            onError.accept("empty_input");
            return;
        }
        String sanitized = sanitizeInput(text);
        if (sanitized == null) {
            onError.accept("invalid_input");
            return;
        }

        String sid = StringUtils.hasText(greenhouseId) ? greenhouseId : "default";
        executor.submit(() -> {
            if (isLlmConfigured()) {
                try {
                    streamLlmWithTools(sanitized, sid, onChunk, onDone);
                    return;
                } catch (Exception e) {
                    log.warn("流式大模型调用失败，降级本地引擎回复: {}", e.getMessage());
                }
            }
            CommandResponse fallback = executeLocalIntent(sanitized);
            String reply = fallback.getResult();
            if (StringUtils.hasText(reply)) {
                onChunk.accept(reply);
            }
            onDone.run();
        });
    }

    // ==================== OpenAI 兼容接口 + 原生 Tool Calling ====================

    @SuppressWarnings("unchecked")
    private String callLlmWithTools(String userText, String sessionId) throws Exception {
        List<Map<String, Object>> messages = buildRequestMessages(sessionId, userText);

        for (int round = 0; round < 3; round++) {
            Map<String, Object> reqBody = new LinkedHashMap<>();
            reqBody.put("model", model);
            reqBody.put("messages", messages);
            reqBody.put("tools", buildToolDefinitions());
            reqBody.put("temperature", 0.3);
            reqBody.put("stream", false);

            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            headers.setBearerAuth(apiKey.trim());

            HttpEntity<String> entity = new HttpEntity<>(objectMapper.writeValueAsString(reqBody), headers);
            Map<String, Object> resp = restTemplate.postForObject(buildCompletionsEndpoint(), entity, Map.class);
            if (resp == null || !resp.containsKey("choices")) {
                break;
            }

            List<Map<String, Object>> choices = (List<Map<String, Object>>) resp.get("choices");
            if (choices == null || choices.isEmpty()) break;

            Map<String, Object> assistantMsg = (Map<String, Object>) choices.get(0).get("message");
            if (assistantMsg == null) break;

            List<Map<String, Object>> toolCalls = (List<Map<String, Object>>) assistantMsg.get("tool_calls");
            if (toolCalls != null && !toolCalls.isEmpty()) {
                messages.add(assistantMsg);
                for (Map<String, Object> tc : toolCalls) {
                    String toolCallId = String.valueOf(tc.get("id"));
                    Map<String, Object> fn = (Map<String, Object>) tc.get("function");
                    String fnName = String.valueOf(fn.get("name"));
                    String argsJson = String.valueOf(fn.getOrDefault("arguments", "{}"));
                    String toolOutput = executeTool(fnName, argsJson);

                    Map<String, Object> toolMsg = new LinkedHashMap<>();
                    toolMsg.put("role", "tool");
                    toolMsg.put("tool_call_id", toolCallId);
                    toolMsg.put("content", toolOutput);
                    messages.add(toolMsg);
                }
                continue;
            }

            String content = assistantMsg.get("content") != null ? String.valueOf(assistantMsg.get("content")).trim() : "";
            if (content.length() > MAX_OUTPUT_LENGTH) {
                content = content.substring(0, MAX_OUTPUT_LENGTH) + "...";
            }
            if (!content.isEmpty()) {
                appendSessionTurn(sessionId, userText, content);
            }
            return content;
        }
        return "";
    }

    private void streamLlmWithTools(String userText, String sessionId,
                                    Consumer<String> onChunk, Runnable onDone) throws Exception {
        List<Map<String, Object>> messages = buildRequestMessages(sessionId, userText);

        for (int round = 0; round < 3; round++) {
            Map<String, Object> reqBody = new LinkedHashMap<>();
            reqBody.put("model", model);
            reqBody.put("messages", messages);
            reqBody.put("tools", buildToolDefinitions());
            reqBody.put("temperature", 0.3);
            reqBody.put("stream", true);

            StringBuilder contentBuilder = new StringBuilder();
            Map<Integer, ToolCallAccumulator> toolCallMap = new TreeMap<>();

            restTemplate.execute(
                    buildCompletionsEndpoint(),
                    HttpMethod.POST,
                    request -> {
                        request.getHeaders().setContentType(MediaType.APPLICATION_JSON);
                        request.getHeaders().setBearerAuth(apiKey.trim());
                        request.getHeaders().add(HttpHeaders.CACHE_CONTROL, "no-cache");
                        objectMapper.writeValue(request.getBody(), reqBody);
                    },
                    response -> {
                        if (response.getStatusCode().value() >= 400) {
                            throw new IOException("LLM HTTP " + response.getStatusCode().value());
                        }
                        try (BufferedReader reader = new BufferedReader(
                                new InputStreamReader(response.getBody(), StandardCharsets.UTF_8))) {
                            String line;
                            while ((line = reader.readLine()) != null) {
                                if (Thread.currentThread().isInterrupted()) break;
                                if (!line.startsWith("data:")) continue;
                                String data = line.substring(5).trim();
                                if (data.isEmpty() || "[DONE]".equals(data)) continue;
                                parseSseChunk(data, contentBuilder, toolCallMap, onChunk);
                            }
                        }
                        return null;
                    }
            );

            if (!toolCallMap.isEmpty()) {
                List<Map<String, Object>> assistantToolCalls = new ArrayList<>();
                for (ToolCallAccumulator acc : toolCallMap.values()) {
                    assistantToolCalls.add(Map.of(
                            "id", acc.id,
                            "type", "function",
                            "function", Map.of("name", acc.name.toString(), "arguments", acc.arguments.toString())
                    ));
                }
                Map<String, Object> assistantMsg = new LinkedHashMap<>();
                assistantMsg.put("role", "assistant");
                assistantMsg.put("content", contentBuilder.length() > 0 ? contentBuilder.toString() : null);
                assistantMsg.put("tool_calls", assistantToolCalls);
                messages.add(assistantMsg);

                for (ToolCallAccumulator acc : toolCallMap.values()) {
                    String toolResult = executeTool(acc.name.toString(), acc.arguments.toString());
                    Map<String, Object> toolMsg = new LinkedHashMap<>();
                    toolMsg.put("role", "tool");
                    toolMsg.put("tool_call_id", acc.id);
                    toolMsg.put("content", toolResult);
                    messages.add(toolMsg);
                }
                continue;
            }

            String finalAnswer = contentBuilder.toString().trim();
            if (!finalAnswer.isEmpty()) {
                appendSessionTurn(sessionId, userText, finalAnswer);
            }
            onDone.run();
            return;
        }
        onDone.run();
    }

    @SuppressWarnings("unchecked")
    private void parseSseChunk(String json, StringBuilder contentBuilder,
                               Map<Integer, ToolCallAccumulator> toolCallMap,
                               Consumer<String> onChunk) {
        try {
            Map<String, Object> chunk = objectMapper.readValue(json, Map.class);
            List<Map<String, Object>> choices = (List<Map<String, Object>>) chunk.get("choices");
            if (choices == null || choices.isEmpty()) return;

            Map<String, Object> delta = (Map<String, Object>) choices.get(0).get("delta");
            if (delta == null) return;

            Object contentObj = delta.get("content");
            if (contentObj instanceof String s && !s.isEmpty()) {
                contentBuilder.append(s);
                onChunk.accept(s);
            }

            List<Map<String, Object>> toolCalls = (List<Map<String, Object>>) delta.get("tool_calls");
            if (toolCalls != null) {
                for (Map<String, Object> tc : toolCalls) {
                    int idx = tc.get("index") instanceof Number n ? n.intValue() : 0;
                    ToolCallAccumulator acc = toolCallMap.computeIfAbsent(idx, k -> new ToolCallAccumulator());
                    if (tc.get("id") instanceof String id && !id.isEmpty()) {
                        acc.id = id;
                    }
                    Map<String, Object> fn = (Map<String, Object>) tc.get("function");
                    if (fn != null) {
                        if (fn.get("name") instanceof String name) acc.name.append(name);
                        if (fn.get("arguments") instanceof String args) acc.arguments.append(args);
                    }
                }
            }
        } catch (Exception ignored) {
        }
    }

    private static class ToolCallAccumulator {
        String id = "call_" + UUID.randomUUID().toString().substring(0, 8);
        final StringBuilder name = new StringBuilder();
        final StringBuilder arguments = new StringBuilder();
    }

    private List<Map<String, Object>> buildRequestMessages(String sessionId, String userText) {
        List<Map<String, Object>> messages = new ArrayList<>();
        messages.add(Map.of("role", "system", "content", SYSTEM_PROMPT));
        List<Map<String, Object>> history = sessionHistory.get(sessionId);
        if (history != null) {
            synchronized (history) {
                messages.addAll(history);
            }
        }
        messages.add(Map.of("role", "user", "content", userText));
        return messages;
    }

    private void appendSessionTurn(String sessionId, String userText, String assistantText) {
        List<Map<String, Object>> history = sessionHistory.computeIfAbsent(
                sessionId, k -> Collections.synchronizedList(new ArrayList<>())
        );
        synchronized (history) {
            history.add(Map.of("role", "user", "content", userText));
            history.add(Map.of("role", "assistant", "content", assistantText));
            while (history.size() > MAX_HISTORY_MESSAGES) {
                history.remove(0);
            }
        }
    }

    private List<Map<String, Object>> buildToolDefinitions() {
        return List.of(
                Map.of(
                        "type", "function",
                        "function", Map.of(
                                "name", "get_greenhouse_overview",
                                "description", "获取所有温室大棚的列表、在线状态、实时温湿度及是否有异常告警",
                                "parameters", Map.of("type", "object", "properties", Map.of())
                        )
                ),
                Map.of(
                        "type", "function",
                        "function", Map.of(
                                "name", "get_sensor_data",
                                "description", "查询指定大棚的最新环境传感器数据（温度、湿度、光照、土壤湿度）及四路设备开关状态",
                                "parameters", Map.of(
                                        "type", "object",
                                        "properties", Map.of(
                                                "greenhouseId", Map.of("type", "string", "description", "大棚ID，如 gh_01")
                                        ),
                                        "required", List.of("greenhouseId")
                                )
                        )
                ),
                Map.of(
                        "type", "function",
                        "function", Map.of(
                                "name", "control_device",
                                "description", "远程开启或关闭指定大棚的现场设备：补光灯(Light)、通风风扇(Motor)、灌溉水泵(Pump)、遮阳帘(Curtain)",
                                "parameters", Map.of(
                                        "type", "object",
                                        "properties", Map.of(
                                                "greenhouseId", Map.of("type", "string", "description", "大棚ID，如 gh_01"),
                                                "device", Map.of("type", "string", "enum", List.of("Light", "Motor", "Pump", "Curtain")),
                                                "turnOn", Map.of("type", "boolean", "description", "true 为开启，false 为关闭")
                                        ),
                                        "required", List.of("greenhouseId", "device", "turnOn")
                                )
                        )
                ),
                Map.of(
                        "type", "function",
                        "function", Map.of(
                                "name", "get_active_warnings",
                                "description", "查询当前尚未解决的阈值告警记录",
                                "parameters", Map.of("type", "object", "properties", Map.of())
                        )
                )
        );
    }

    private String executeTool(String toolName, String argsJson) {
        try {
            Map<String, Object> args = StringUtils.hasText(argsJson)
                    ? objectMapper.readValue(argsJson, new TypeReference<>() {})
                    : Map.of();

            switch (toolName) {
                case "get_greenhouse_overview" -> {
                    List<GreenhouseOverviewResponse> list = overviewService.getOverview();
                    return objectMapper.writeValueAsString(list);
                }
                case "get_sensor_data" -> {
                    String ghId = resolveGreenhouseId(String.valueOf(args.getOrDefault("greenhouseId", "")));
                    Map<String, Object> data = sensorService.getLatestSensorData(ghId);
                    return objectMapper.writeValueAsString(Map.of("greenhouseId", ghId, "data", data));
                }
                case "control_device" -> {
                    String ghId = resolveGreenhouseId(String.valueOf(args.getOrDefault("greenhouseId", "")));
                    String device = String.valueOf(args.getOrDefault("device", "Light"));
                    boolean turnOn = Boolean.parseBoolean(String.valueOf(args.getOrDefault("turnOn", "true")));
                    Map<String, Object> res = deviceCommandService.buildAndSendCommand(ghId, device, turnOn);
                    return objectMapper.writeValueAsString(res);
                }
                case "get_active_warnings" -> {
                    List<Warning> list = warningMapper.selectList(
                            new LambdaQueryWrapper<Warning>()
                                    .ne(Warning::getStatus, "resolved")
                                    .orderByDesc(Warning::getTime)
                                    .last("LIMIT 10")
                    );
                    return objectMapper.writeValueAsString(list);
                }
                default -> {
                    return "{\"error\":\"unknown_tool\"}";
                }
            }
        } catch (Exception e) {
            log.warn("AI 工具 [{}] 执行失败: {}", toolName, e.getMessage());
            return "{\"error\":\"" + e.getMessage() + "\"}";
        }
    }

    // ==================== 本地零依赖语义环控兜底引擎 ====================

    private CommandResponse executeLocalIntent(String text) {
        String lower = text.toLowerCase();
        String targetGh = extractGreenhouseFromText(text);

        // 1. 设备控制意图识别
        Boolean turnOn = null;
        if (containsAny(lower, "打开", "开启", "启动", "开一下", "调开", "turn on")) {
            turnOn = true;
        } else if (containsAny(lower, "关闭", "关掉", "停止", "关一下", "关上", "turn off")) {
            turnOn = false;
        }

        String targetDevice = null;
        String deviceCn = null;
        if (containsAny(lower, "补光灯", "灯光", "照明", "灯", "light")) {
            targetDevice = "Light";
            deviceCn = "补光灯";
        } else if (containsAny(lower, "风扇", "风机", "通风", "排风", "电机", "motor", "fan")) {
            targetDevice = "Motor";
            deviceCn = "环流风机";
        } else if (containsAny(lower, "水泵", "灌溉", "浇水", "滴灌", "pump")) {
            targetDevice = "Pump";
            deviceCn = "灌溉水泵";
        } else if (containsAny(lower, "遮阳帘", "遮阳", "卷帘", "窗帘", "curtain")) {
            targetDevice = "Curtain";
            deviceCn = "电动遮阳帘";
        }

        if (turnOn != null && targetDevice != null) {
            try {
                deviceCommandService.buildAndSendCommand(targetGh, targetDevice, turnOn);
                String actionCn = turnOn ? "开启" : "关闭";
                String reply = String.format("已为您向温室 [%s] 下发指令：%s%s。", targetGh, actionCn, deviceCn);
                return new CommandResponse(turnOn ? "turn_on" : "turn_off", targetDevice, reply, reply);
            } catch (Exception e) {
                String err = "下发设备控制指令失败：" + e.getMessage();
                return new CommandResponse("error", targetDevice, err, err);
            }
        }

        // 2. 告警查询意图
        if (containsAny(lower, "告警", "报警", "异常", "故障", "风险")) {
            try {
                List<Warning> warnings = warningMapper.selectList(
                        new LambdaQueryWrapper<Warning>()
                                .ne(Warning::getStatus, "resolved")
                                .orderByDesc(Warning::getTime)
                                .last("LIMIT 5")
                );
                if (warnings == null || warnings.isEmpty()) {
                    String ok = "当前所有温室舱室运行平稳，没有未解决的活跃告警。";
                    return new CommandResponse("query_warning", "none", ok, ok);
                }
                StringBuilder sb = new StringBuilder(String.format("当前共有 %d 条待关注告警：\n", warnings.size()));
                for (Warning w : warnings) {
                    sb.append("• [").append(w.getDeviceName()).append("] ")
                      .append(w.getStatus()).append(" — ")
                      .append(w.getContent() != null ? w.getContent() : "阈值越界").append("\n");
                }
                String res = sb.toString().trim();
                return new CommandResponse("query_warning", "none", res, res);
            } catch (Exception e) {
                log.warn("查询告警失败: {}", e.getMessage());
            }
        }

        // 3. 大棚列表与总览意图
        if (containsAny(lower, "哪些大棚", "大棚列表", "所有大棚", "全部大棚", "温室列表", "总览", "概览", "几个大棚")) {
            try {
                List<GreenhouseOverviewResponse> list = overviewService.getOverview();
                if (list == null || list.isEmpty()) {
                    String empty = "当前系统暂未录入大棚绑定数据，可前往「温室矩阵」页面创建。";
                    return new CommandResponse("query_overview", "none", empty, empty);
                }
                long online = list.stream().filter(g -> "online".equals(g.getDeviceStatus())).count();
                StringBuilder sb = new StringBuilder(
                        String.format("系统当前共接入 %d 座温室（%d 座在线）：\n", list.size(), online));
                for (GreenhouseOverviewResponse g : list) {
                    GreenhouseOverviewResponse.LatestData d = g.getLatestData();
                    String metrics = d != null
                            ? String.format("温度 %s°C，湿度 %s%%，光照 %s Lux",
                                    fmtNum(d.getTemperature()), fmtNum(d.getHumidity()), fmtNum(d.getLuminance()))
                            : "暂无实时读数";
                    sb.append(String.format("• %s (%s) [%s]：%s%s\n",
                            g.getName(), g.getGreenhouseId(),
                            "online".equals(g.getDeviceStatus()) ? "在线" : "离线",
                            metrics, Boolean.TRUE.equals(g.getHasWarning()) ? " [存在告警]" : ""));
                }
                String res = sb.toString().trim();
                return new CommandResponse("query_overview", "none", res, res);
            } catch (Exception e) {
                log.warn("查询总览失败: {}", e.getMessage());
            }
        }

        // 4. 实时传感器数据意图
        if (containsAny(lower, "温度", "湿度", "光照", "土壤", "数据", "环境", "多少度", "情况", "状态", "传感器")) {
            try {
                Map<String, Object> data = sensorService.getLatestSensorData(targetGh);
                if (data == null || data.isEmpty()) {
                    String noData = String.format("温室 [%s] 暂未上报传感器读数，请确认采集网关或模拟器在线。", targetGh);
                    return new CommandResponse("query_sensor", "none", noData, noData);
                }
                String summary = String.format(
                        "温室 [%s] 实时环境读数：\n" +
                        "• 空气温度：%s °C\n" +
                        "• 空气湿度：%s %%\n" +
                        "• 光照强度：%s Lux\n" +
                        "• 土壤含水率：%s %%\n" +
                        "• 执行回路：补光灯[%s] · 风机[%s] · 水泵[%s] · 遮阳帘[%s]",
                        targetGh,
                        fmtObj(data.get("Temperature")),
                        fmtObj(data.get("Humidity")),
                        fmtObj(data.get("Luminance")),
                        fmtObj(data.get("SoilMoisture")),
                        onOffCn(data.get("LightStatus")),
                        onOffCn(data.get("MotorStatus")),
                        onOffCn(data.get("PumpStatus")),
                        onOffCn(data.get("CurtainStatus"))
                );
                return new CommandResponse("query_sensor", "none", summary, summary);
            } catch (Exception e) {
                log.warn("查询传感器失败: {}", e.getMessage());
            }
        }

        String help = "您好！我是内置智慧温室环控助手。您可以直接对我说：\n" +
                "1. 「查看所有大棚总览」或「查询 1 号大棚实时温湿度」\n" +
                "2. 「打开 1 号大棚补光灯」或「关闭通风风扇 / 水泵 / 遮阳帘」\n" +
                "3. 「查看当前活跃告警」\n" +
                "（提示：在 .env 中配置 LLM_API_KEY 后即可开启完整大模型深度农艺问答能力）";
        return new CommandResponse("agent_response", "agent", help, "您好，我可以帮您查询大棚实时温湿度、排查告警或远程开关设备。");
    }

    private String resolveGreenhouseId(String candidate) {
        if (StringUtils.hasText(candidate)) return candidate.trim();
        try {
            List<GreenhouseOverviewResponse> list = overviewService.getOverview();
            if (list != null && !list.isEmpty()) {
                return list.get(0).getGreenhouseId();
            }
        } catch (Exception ignored) {
        }
        return "gh_01";
    }

    private String extractGreenhouseFromText(String text) {
        Matcher idMatcher = GH_ID_PATTERN.matcher(text);
        if (idMatcher.find()) {
            return idMatcher.group(1).toLowerCase();
        }
        Matcher numMatcher = GH_NUM_PATTERN.matcher(text);
        if (numMatcher.find()) {
            int n = Integer.parseInt(numMatcher.group(1));
            return String.format("gh_%02d", n);
        }
        return resolveGreenhouseId(null);
    }

    private boolean containsAny(String str, String... keywords) {
        for (String kw : keywords) {
            if (str.contains(kw)) return true;
        }
        return false;
    }

    private String fmtNum(Double v) {
        return v == null ? "--" : String.format("%.1f", v);
    }

    private String fmtObj(Object v) {
        if (v instanceof Number n) return String.format("%.1f", n.doubleValue());
        return v != null ? String.valueOf(v) : "--";
    }

    private String onOffCn(Object v) {
        return "ON".equalsIgnoreCase(String.valueOf(v)) ? "运行中" : "待命";
    }
}
