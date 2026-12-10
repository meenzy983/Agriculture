package com.greenhouse.config;

import cn.smartjavaai.speech.tts.config.TtsModelConfig;
import cn.smartjavaai.speech.tts.entity.SherpaTtsParams;
import cn.smartjavaai.speech.tts.enums.TtsModelEnum;
import cn.smartjavaai.speech.tts.factory.TtsModelFactory;
import cn.smartjavaai.speech.tts.model.TtsModel;
import cn.smartjavaai.common.enums.DeviceEnum;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.nio.file.Path;
import java.nio.file.Paths;

@Configuration
public class TtsConfig {

    private static final Logger log = LoggerFactory.getLogger(TtsConfig.class);

    @Value("${vosk.tts.model-path:}")
    private String modelPath;

    @Value("${vosk.tts.model-name:model.onnx}")
    private String modelName;

    @Value("${vosk.tts.lib-path:}")
    private String libPath;

    @Value("${vosk.tts.speaker-id:0}")
    private int speakerId;

    @Value("${vosk.tts.output-dir:./tts-output}")
    private String outputDir;

    @Value("${vosk.tts.enabled:false}")
    private boolean enabled;

    @Value("${vosk.tts.vocoder-path:}")
    private String vocoderPath;

    @Value("${vosk.tts.lexicon-path:}")
    private String lexiconPath;

    @Value("${vosk.tts.tokens-path:}")
    private String tokensPath;

    @Value("${vosk.tts.num-threads:2}")
    private int numThreads;

    @Bean
    public TtsModel ttsModel() {
        if (!enabled) {
            log.info("TTS 功能已禁用");
            return null;
        }

        log.info("初始化 matcha-icefall-zh-baker TTS 模型...");
        try {
            if (!Paths.get(modelPath).toFile().exists()) {
                log.error("TTS 模型目录不存在: {}", modelPath);
                return null;
            }

            TtsModelConfig modelConfig = new TtsModelConfig();
            modelConfig.setModelEnum(TtsModelEnum.SHERPA_MATCHA);
            modelConfig.setModelPath(modelPath);
            modelConfig.setModelName(modelName);
            if (libPath != null && !libPath.isEmpty()) {
                modelConfig.setLibPath(Path.of(libPath));
            }
            modelConfig.setDevice(DeviceEnum.CPU);
            modelConfig.putCustomParam("modelType", "matcha");
            modelConfig.putCustomParam("vocoder", vocoderPath);
            modelConfig.putCustomParam("lexicon", lexiconPath);
            modelConfig.putCustomParam("tokens", tokensPath);
            modelConfig.putCustomParam("numThreads", numThreads);
            modelConfig.putCustomParam("debug", false);

            TtsModel model = TtsModelFactory.getInstance().getModel(modelConfig);
            log.info("Matcha-TTS 模型加载成功 (speakerId={})", speakerId);
            return model;
        } catch (Exception e) {
            log.error("TTS 模型初始化失败: {}", e.getMessage(), e);
            return null;
        }
    }

    @Bean
    public SherpaTtsParams ttsParams() {
        SherpaTtsParams params = new SherpaTtsParams();
        params.setSpeakerId(speakerId);
        return params;
    }

    public String getOutputDir() {
        return outputDir;
    }
}