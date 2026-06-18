package com.greenhouse.ai.vosk.config;

import com.k2fsa.sherpa.onnx.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.io.File;

@Configuration
public class WakeWordConfig {

    private static final Logger log = LoggerFactory.getLogger(WakeWordConfig.class);

    @Value("${vosk.wakeword.encoder:}")
    private String encoder;

    @Value("${vosk.wakeword.decoder:}")
    private String decoder;

    @Value("${vosk.wakeword.joiner:}")
    private String joiner;

    @Value("${vosk.wakeword.tokens:}")
    private String tokens;

    @Value("${vosk.wakeword.keywords:}")
    private String keywordsFile;

    @Value("${vosk.wakeword.num-threads:1}")
    private int numThreads;

    @Value("${vosk.wakeword.enabled:false}")
    private boolean enabled;

    @Bean
    public KeywordSpotter keywordSpotter() {
        if (!enabled) {
            log.info("唤醒词功能已禁用 (vosk.wakeword.enabled=false)");
            return null;
        }
        
        log.info("初始化唤醒词检测器...");
        try {
            if (!new File(encoder).exists()) {
                log.error("唤醒词 encoder 文件不存在: {}", encoder);
                return null;
            }
            
            OnlineTransducerModelConfig transducer = OnlineTransducerModelConfig.builder()
                    .setEncoder(encoder)
                    .setDecoder(decoder)
                    .setJoiner(joiner)
                    .build();

            OnlineModelConfig modelConfig = OnlineModelConfig.builder()
                    .setTransducer(transducer)
                    .setTokens(tokens)
                    .setNumThreads(numThreads)
                    .setDebug(false)
                    .build();

            KeywordSpotterConfig config = KeywordSpotterConfig.builder()
                    .setOnlineModelConfig(modelConfig)
                    .setKeywordsFile(keywordsFile)
                    .build();

            log.info("唤醒词检测器初始化成功");
            return new KeywordSpotter(config);
        } catch (Exception e) {
            log.error("唤醒词检测器初始化失败: {}", e.getMessage());
            return null;
        }
    }
}
