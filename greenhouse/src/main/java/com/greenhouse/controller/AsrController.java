package com.greenhouse.controller;

import com.greenhouse.common.result.Result;
import com.greenhouse.dto.request.AsrRequest;
import com.greenhouse.dto.response.AsrResponse;
import com.greenhouse.service.AsrService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/asr")
public class AsrController {

    private static final Logger log = LoggerFactory.getLogger(AsrController.class);

    private final AsrService asrService;

    @Autowired
    public AsrController(AsrService asrService) {
        this.asrService = asrService;
    }

    @GetMapping("/health")
    public Result<Object> health() {
        return Result.success(Map.of(
            "modelLoaded", asrService.isModelLoaded()
        ));
    }

    @PostMapping("/recognize")
    public Result<AsrResponse> recognize(@RequestBody AsrRequest request) {
        try {
            if (request.getAudio() == null || request.getAudio().isEmpty()) {
                return Result.error(400, "audio字段不能为空");
            }
            if (request.getAudio().length() > 7_000_000) { // base64 约 5MB 音频
                return Result.error(400, "音频数据过大");
            }

            byte[] audioData = java.util.Base64.getDecoder().decode(request.getAudio());
            String text = asrService.recognize(audioData);

            return Result.success(new AsrResponse(text));
        } catch (Exception e) {
            log.error("语音识别失败", e);
            return Result.error(500, "语音识别失败: " + e.getMessage());
        }
    }
}
