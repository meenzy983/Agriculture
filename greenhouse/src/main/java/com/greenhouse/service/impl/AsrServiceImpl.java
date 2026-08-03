package com.greenhouse.service.impl;
import com.greenhouse.service.AsrService;

import com.k2fsa.sherpa.onnx.OnlineRecognizer;
import com.k2fsa.sherpa.onnx.OnlineStream;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import jakarta.annotation.PreDestroy;

@Service
public class AsrServiceImpl implements AsrService {

    private static final Logger log = LoggerFactory.getLogger(AsrService.class);
    private static final int SAMPLE_RATE = 16000;

    private final OnlineRecognizer onlineRecognizer;

    @Autowired(required = false)
    public AsrServiceImpl(OnlineRecognizer onlineRecognizer) {
        this.onlineRecognizer = onlineRecognizer;
        if (onlineRecognizer != null) {
            log.info("ASR识别器已初始化");
        } else {
            log.warn("ASR识别器未配置，将无法进行语音识别");
        }
    }

    public AsrServiceImpl() {
        this.onlineRecognizer = null;
        log.warn("ASR识别器未初始化（无参构造函数）");
    }

    @Override
    public String recognize(byte[] audioData) {
        if (onlineRecognizer == null) {
            throw new RuntimeException("ASR模型未加载，请检查配置");
        }

        if (audioData == null || audioData.length == 0) {
            return "";
        }

        OnlineStream stream = onlineRecognizer.createStream();
        try {
            float[] samples = bytesToFloats(audioData);
            stream.acceptWaveform(samples, SAMPLE_RATE);

            float[] tailPaddings = new float[(int) (0.8 * SAMPLE_RATE)];
            stream.acceptWaveform(tailPaddings, SAMPLE_RATE);

            while (onlineRecognizer.isReady(stream)) {
                onlineRecognizer.decode(stream);
            }

            String text = onlineRecognizer.getResult(stream).getText();
            if (text != null) {
                text = text.trim();
            }
            return text != null ? text : "";
        } catch (Exception e) {
            log.error("语音识别失败", e);
            throw new RuntimeException("语音识别失败: " + e.getMessage());
        } finally {
            stream.release();
        }
    }

    @Override
    public boolean isModelLoaded() {
        return onlineRecognizer != null;
    }

    @PreDestroy
    @Override
    public void destroy() {
        if (onlineRecognizer != null) {
            onlineRecognizer.release();
            log.info("ASR识别器已释放");
        }
    }

    private float[] bytesToFloats(byte[] bytes) {
        float[] floats = new float[bytes.length / 2];
        for (int i = 0; i < floats.length; i++) {
            short s = (short) ((bytes[i * 2 + 1] << 8) | (bytes[i * 2] & 0xFF));
            floats[i] = s / 32768.0f;
        }
        return floats;
    }
}
