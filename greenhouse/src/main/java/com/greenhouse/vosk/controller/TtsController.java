package com.greenhouse.vosk.controller;

import com.greenhouse.common.result.Result;
import com.greenhouse.vosk.dto.request.TtsRequest;
import com.greenhouse.vosk.dto.response.TtsResponse;
import com.greenhouse.vosk.service.TtsService;
import javax.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/tts")
@CrossOrigin(origins = "*")
public class TtsController {

    private static final Logger log = LoggerFactory.getLogger(TtsController.class);

    private final TtsService ttsService;

    @Autowired
    public TtsController(TtsService ttsService) {
        this.ttsService = ttsService;
    }

    @PostMapping
    public ResponseEntity<byte[]> synthesize(@Valid @RequestBody TtsRequest request) {
        try {
            log.info("收到TTS请求: text=\"{}\"", request.getText());
            byte[] audioData = ttsService.synthesize(request.getText(), request.getSpeakerId());

            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.parseMediaType("audio/wav"));
            headers.setContentLength(audioData.length);

            return ResponseEntity.ok()
                    .headers(headers)
                    .body(audioData);
        } catch (Exception e) {
            log.error("TTS合成失败", e);
            return ResponseEntity.internalServerError().build();
        }
    }

    @PostMapping("/synthesize-with-save")
    public ResponseEntity<Result<TtsResponse>> synthesizeWithSave(
            @Valid @RequestBody TtsRequest request) {
        try {
            log.info("收到TTS请求(保存文件): text=\"{}\"", request.getText());
            byte[] audioData = ttsService.synthesize(request.getText(), request.getSpeakerId(), true);

            TtsResponse response = new TtsResponse(audioData.length, ttsService.getOutputDir());

            return ResponseEntity.ok(Result.success(response));
        } catch (Exception e) {
            log.error("TTS合成失败", e);
            return ResponseEntity.internalServerError()
                    .body(Result.error(500, "TTS合成失败: " + e.getMessage()));
        }
    }

    @GetMapping("/health")
    public Result<String> health() {
        return Result.success("TTS服务正常");
    }

    @GetMapping("/output-dir")
    public Result<Map<String, String>> getOutputDir() {
        return Result.success(Map.of("outputDir", ttsService.getOutputDir()));
    }
}
