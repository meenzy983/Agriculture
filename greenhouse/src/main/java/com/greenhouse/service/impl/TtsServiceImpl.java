package com.greenhouse.service.impl;
import com.greenhouse.service.TtsService;

import cn.smartjavaai.speech.tts.entity.SherpaTtsParams;
import cn.smartjavaai.speech.tts.model.TtsModel;
import cn.smartjavaai.common.entity.R;
import ai.djl.modality.audio.Audio;
import cn.smartjavaai.speech.utils.AudioUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.UUID;

@Service
public class TtsServiceImpl implements TtsService {

    private static final Logger log = LoggerFactory.getLogger(TtsService.class);

    private final TtsModel ttsModel;
    private final SherpaTtsParams defaultParams;
    private final String outputDir;
    private final boolean modelLoaded;

    @Autowired(required = false)
    public TtsServiceImpl(TtsModel ttsModel, SherpaTtsParams ttsParams,
                      @Value("${vosk.tts.output-dir:./tts-output}") String outputDir) {
        this.ttsModel = ttsModel;
        this.defaultParams = ttsParams;
        this.outputDir = outputDir;
        this.modelLoaded = ttsModel != null;
        
        if (modelLoaded) {
            log.info("TTS模型已初始化");
        } else {
            log.warn("TTS模型未配置，将无法进行语音合成");
        }
        initOutputDir();
    }

    public TtsServiceImpl() {
        this.ttsModel = null;
        this.defaultParams = null;
        this.outputDir = "./tts-output";
        this.modelLoaded = false;
        initOutputDir();
    }

    private void initOutputDir() {
        try {
            Path dir = Paths.get(outputDir);
            if (!Files.exists(dir)) {
                Files.createDirectories(dir);
                log.info("创建TTS输出目录: {}", outputDir);
            }
        } catch (IOException e) {
            log.error("创建TTS输出目录失败: {}", outputDir, e);
        }
    }

    @Override
    public byte[] synthesize(String text) {
        return synthesize(text, null);
    }

    @Override
    public byte[] synthesize(String text, Integer speakerId) {
        return synthesize(text, speakerId, true);
    }

    @Override
    public byte[] synthesize(String text, Integer speakerId, boolean saveToFile) {
        if (ttsModel == null) {
            throw new RuntimeException("TTS模型未加载，请检查配置");
        }

        long startTime = System.nanoTime();

        SherpaTtsParams params = new SherpaTtsParams();
        if (speakerId != null) {
            params.setSpeakerId(speakerId);
        } else if (defaultParams != null) {
            params.setSpeakerId(defaultParams.getSpeakerId());
        }

        R<Audio> result = ttsModel.generate(text, params);

        long elapsed = (System.nanoTime() - startTime) / 1_000_000;
        log.info("TTS合成完成: text=\"{}\", 耗时={}ms", text, elapsed);

        if (!result.isSuccess()) {
            throw new RuntimeException("TTS合成失败: " + result.getMessage());
        }

        Audio audio = result.getData();
        Path tmpWav;
        byte[] wavBytes;

        try {
            tmpWav = Files.createTempFile("tts_", ".wav");
            AudioUtils.saveToWav(audio, tmpWav.toString());
            wavBytes = Files.readAllBytes(tmpWav);

            if (saveToFile) {
                String fileName = generateFileName(text);
                Path outputPath = Paths.get(outputDir, fileName);
                Files.write(outputPath, wavBytes);
                log.info("音频已保存: {}", outputPath);
            }

            Files.deleteIfExists(tmpWav);
            return wavBytes;
        } catch (IOException e) {
            throw new RuntimeException("音频文件处理失败", e);
        }
    }

    private String generateFileName(String text) {
        String dateStr = new SimpleDateFormat("yyyyMMdd_HHmmss").format(new Date());
        String uuid = UUID.randomUUID().toString().substring(0, 8);
        String prefix = text.length() > 10 ? text.substring(0, 10) : text;
        prefix = prefix.replaceAll("[\\\\/:*?\"<>|]", "_");
        return String.format("%s_%s_%s.wav", dateStr, uuid, prefix);
    }

    @Override
    public String getOutputDir() {
        return outputDir;
    }

    @Override
    public boolean isModelLoaded() {
        return modelLoaded;
    }

    @Override
    public int getSampleRate() {
        return 22050;
    }
}
