package com.greenhouse.service.impl;
import com.greenhouse.service.WakeWordService;

import com.k2fsa.sherpa.onnx.KeywordSpotter;
import com.k2fsa.sherpa.onnx.OnlineStream;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import jakarta.annotation.PreDestroy;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;

@Service
public class WakeWordServiceImpl implements WakeWordService {

    private static final Logger log = LoggerFactory.getLogger(WakeWordService.class);

    private final KeywordSpotter keywordSpotter;
    private final AtomicBoolean isListening = new AtomicBoolean(false);

    private final Map<String, OnlineStream> streams = new ConcurrentHashMap<>();

    @Autowired(required = false)
    public WakeWordServiceImpl(KeywordSpotter keywordSpotter) {
        this.keywordSpotter = keywordSpotter;
        if (keywordSpotter != null) {
            log.info("唤醒词检测器已初始化");
        } else {
            log.warn("唤醒词检测器未配置，将无法检测唤醒词");
        }
    }

    public WakeWordServiceImpl() {
        this.keywordSpotter = null;
        log.warn("唤醒词检测器未初始化（无参构造函数）");
    }

    @Override
    public String createStream(String sessionId) {
        if (keywordSpotter == null) return null;
        if (streams.containsKey(sessionId)) return sessionId;

        OnlineStream stream = keywordSpotter.createStream();
        streams.put(sessionId, stream);
        log.debug("为session {} 创建唤醒词流", sessionId);
        return sessionId;
    }

    @Override
    public void destroyStream(String sessionId) {
        OnlineStream stream = streams.remove(sessionId);
        if (stream != null) {
            stream.release();
            log.debug("释放session {} 的唤醒词流", sessionId);
        }
    }

    @Override
    public boolean detect(String sessionId, byte[] audioData) {
        if (keywordSpotter == null) return false;

        OnlineStream stream = streams.get(sessionId);
        if (stream == null) {
            stream = keywordSpotter.createStream();
            streams.put(sessionId, stream);
        }

        if (audioData == null || audioData.length == 0) return false;

        float[] samples = bytesToFloats(audioData);
        stream.acceptWaveform(samples, 16000);

        while (keywordSpotter.isReady(stream)) {
            keywordSpotter.decode(stream);
        }

        String keyword = keywordSpotter.getResult(stream).getKeyword();
        log.debug("KeywordSpotter result: keyword='{}'", keyword);
        if (keyword != null && !keyword.isEmpty()) {
            log.info("检测到唤醒词: {}", keyword);
            keywordSpotter.reset(stream);
            return true;
        }
        return false;
    }

    @Override
    public void resetStream(String sessionId) {
        OnlineStream stream = streams.get(sessionId);
        if (stream != null && keywordSpotter != null) {
            keywordSpotter.reset(stream);
        }
    }

    @Override
    public boolean isListening() {
        return isListening.get();
    }

    @Override
    public void setListening(boolean value) {
        isListening.set(value);
    }

    @Override
    public boolean isModelLoaded() {
        return keywordSpotter != null;
    }

    @PreDestroy
    @Override
    public void destroy() {
        streams.forEach((k, v) -> v.release());
        streams.clear();
        if (keywordSpotter != null) {
            keywordSpotter.release();
            log.info("唤醒词检测器已释放");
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
