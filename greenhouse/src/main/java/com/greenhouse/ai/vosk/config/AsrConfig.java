package com.greenhouse.ai.vosk.config;

import com.k2fsa.sherpa.onnx.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.io.File;

@Configuration
public class AsrConfig {

    private static final Logger log = LoggerFactory.getLogger(AsrConfig.class);

    @Value("${vosk.asr.encoder:}")
    private String encoder;

    @Value("${vosk.asr.decoder:}")
    private String decoder;

    @Value("${vosk.asr.tokens:}")
    private String tokens;

    @Value("${vosk.asr.num-threads:4}")
    private int numThreads;

    @Value("${vosk.asr.sample-rate:16000}")
    private int sampleRate;

    @Value("${vosk.asr.enabled:false}")
    private boolean enabled;

    @Bean
    public OnlineRecognizer onlineRecognizer() {
        if (!enabled) {
            log.info("ASR 功能已禁用 (vosk.asr.enabled=false)");
            return null;
        }
        
        log.info("初始化 ASR 识别器...");
        try {
            if (!new File(encoder).exists()) {
                log.error("ASR encoder 文件不存在: {}", encoder);
                return null;
            }
            
            OnlineParaformerModelConfig paraformer = OnlineParaformerModelConfig.builder()
                    .setEncoder(encoder)
                    .setDecoder(decoder)
                    .build();

            OnlineModelConfig modelConfig = OnlineModelConfig.builder()
                    .setParaformer(paraformer)
                    .setTokens(tokens)
                    .setNumThreads(numThreads)
                    .setDebug(false)
                    .build();

            OnlineRecognizerConfig config = OnlineRecognizerConfig.builder()
                    .setOnlineModelConfig(modelConfig)
                    .setDecodingMethod("greedy_search")
                    .build();

            log.info("ASR 识别器初始化成功");
            return new OnlineRecognizer(config);
        } catch (Exception e) {
            log.error("ASR 识别器初始化失败: {}", e.getMessage());
            return null;
        }
    }
}
