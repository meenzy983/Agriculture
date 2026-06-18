package com.greenhouse.ai.vosk.controller;

import com.greenhouse.common.result.Result;
import com.greenhouse.ai.vosk.service.AsrService;
import com.greenhouse.ai.vosk.service.TtsService;
import com.greenhouse.ai.vosk.service.WakeWordService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api")
public class HealthController {

    private final TtsService ttsService;
    private final AsrService asrService;
    private final WakeWordService wakeWordService;

    @Autowired(required = false)
    public HealthController(TtsService ttsService, AsrService asrService, WakeWordService wakeWordService) {
        this.ttsService = ttsService;
        this.asrService = asrService;
        this.wakeWordService = wakeWordService;
    }

    @GetMapping("/health")
    public Result<Map<String, Object>> health() {
        return Result.success(Map.of(
            "status", "UP",
            "tts", Map.of(
                "modelLoaded", ttsService != null && ttsService.isModelLoaded()
            ),
            "asr", Map.of(
                "modelLoaded", asrService != null && asrService.isModelLoaded()
            ),
            "wakeword", Map.of(
                "modelLoaded", wakeWordService != null && wakeWordService.isModelLoaded()
            )
        ));
    }
}
