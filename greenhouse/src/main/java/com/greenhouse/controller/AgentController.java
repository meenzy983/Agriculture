package com.greenhouse.controller;

import com.greenhouse.common.result.Result;
import com.greenhouse.dto.response.CommandResponse;
import com.greenhouse.service.AgentService;
import com.greenhouse.service.AsrService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/agent")
public class AgentController {

    private static final Logger log = LoggerFactory.getLogger(AgentController.class);

    private final AgentService agentService;
    private final AsrService asrService;

    @Autowired
    public AgentController(AgentService agentService, AsrService asrService) {
        this.agentService = agentService;
        this.asrService = asrService;
    }

    @PostMapping("/execute")
    public Result<CommandResponse> executeText(@RequestBody Map<String, String> request) {
        String text = request.get("text");
        String sessionId = request.get("sessionId");
        log.info("收到文本指令: text={}, sessionId={}", text, sessionId);
        CommandResponse response = agentService.execute(text, sessionId);
        return Result.success(response);
    }

    @PostMapping("/recognize")
    public Result<Map<String, String>> recognizeAudio(@RequestBody Map<String, String> request) {
        try {
            String base64Audio = request.get("audio");
            if (base64Audio == null || base64Audio.isEmpty()) {
                return Result.error(400, "audio字段不能为空");
            }
            if (base64Audio.length() > 7_000_000) { // base64 约 5MB 音频
                return Result.error(400, "音频数据过大");
            }
            byte[] audioData = java.util.Base64.getDecoder().decode(base64Audio);
            String text = asrService.recognize(audioData);
            log.info("ASR识别结果: {}", text);
            return Result.success(Map.of("text", text));
        } catch (Exception e) {
            log.error("ASR识别失败", e);
            return Result.error(500, "识别失败: " + e.getMessage());
        }
    }
}
