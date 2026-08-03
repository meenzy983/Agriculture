package com.greenhouse.controller;

import com.greenhouse.common.result.Result;
import com.greenhouse.service.AgentService;
import com.greenhouse.service.AsrService;
import com.greenhouse.service.TtsService;
import com.greenhouse.service.WakeWordService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import jakarta.annotation.PreDestroy;
import javax.sound.sampled.*;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.ConcurrentHashMap;

@RestController
@RequestMapping("/api/microphone")
public class MicrophoneController {

    private static final Logger log = LoggerFactory.getLogger(MicrophoneController.class);
    private static final int TARGET_SAMPLE_RATE = 16000;
    private static final int BUFFER_SIZE = 4096;
    private static final int MAX_AUDIO_BUFFER_MS = 5000;
    private static final float ENERGY_THRESHOLD = 100f;

    private final WakeWordService wakeWordService;
    private final AsrService asrService;
    private final TtsService ttsService;
    private final AgentService agentService;

    private TargetDataLine mic;
    private int micNativeSampleRate;
    private Thread listenThread;
    private final AtomicBoolean isListening = new AtomicBoolean(false);
    private final AtomicBoolean isAwakened = new AtomicBoolean(false);
    private final AtomicBoolean isSpeaking = new AtomicBoolean(false);
    private final AtomicBoolean isTtsPlaying = new AtomicBoolean(false);
    private final AtomicBoolean isAgentProcessing = new AtomicBoolean(false);
    private final CopyOnWriteArrayList<Map<String, String>> conversationHistory = new CopyOnWriteArrayList<>();
    private final ScheduledExecutorService timerScheduler = Executors.newSingleThreadScheduledExecutor();
    private volatile long wakeRemainingMs = 5000L;
    private ScheduledFuture<?> wakeTimerFuture;

    private final ConcurrentHashMap<String, SseEmitter> sseClients = new ConcurrentHashMap<>();
    private static final long SSE_DEFAULT_TIMEOUT = 30 * 60 * 1000L;

    @Autowired
    public MicrophoneController(WakeWordService wakeWordService, AsrService asrService,
                                TtsService ttsService, AgentService agentService) {
        this.wakeWordService = wakeWordService;
        this.asrService = asrService;
        this.ttsService = ttsService;
        this.agentService = agentService;

        if (wakeWordService.isModelLoaded()) {
            wakeWordService.createStream("server-mic");
        }
        if (!asrService.isModelLoaded()) {
            log.warn("ASR识别器未加载，语音识别功能将受限");
        }
        if (!ttsService.isModelLoaded()) {
            log.warn("TTS模型未加载，语音合成功能将受限");
        }
    }

    @PreDestroy
    public void destroy() {
        cancelWakeTimer();
        timerScheduler.shutdown();
        sseClients.values().forEach(emitter -> {
            try { emitter.complete(); } catch (Exception ignored) {}
        });
        sseClients.clear();
        log.info("MicrophoneController 已销毁");
    }

    @GetMapping("/health")
    public Result<Map<String, Object>> health() {
        return Result.success(Map.of(
            "listening", isListening.get(),
            "awakened", isAwakened.get(),
            "wakeWordLoaded", wakeWordService.isModelLoaded(),
            "asrLoaded", asrService.isModelLoaded(),
            "ttsLoaded", ttsService.isModelLoaded()
        ));
    }

    @GetMapping("/stream")
    public SseEmitter stream() {
        String clientId = String.valueOf(System.currentTimeMillis());
        SseEmitter emitter = new SseEmitter(SSE_DEFAULT_TIMEOUT);

        sseClients.put(clientId, emitter);

        emitter.onCompletion(() -> {
            sseClients.remove(clientId);
            log.info("SSE客户端断开: {}", clientId);
        });
        emitter.onTimeout(() -> {
            sseClients.remove(clientId);
            log.info("SSE客户端超时: {}", clientId);
        });
        emitter.onError(e -> {
            sseClients.remove(clientId);
            log.debug("SSE客户端错误: {} - {}", clientId, e.getMessage());
        });

        try {
            emitter.send(SseEmitter.event()
                .name("connected")
                .data(Map.of("status", "connected", "clientId", clientId)));
        } catch (Exception e) {
            log.error("发送SSE初始消息失败", e);
        }

        log.info("SSE客户端已连接: {}", clientId);
        return emitter;
    }

    private void broadcastToClients(String eventName, Object data) {
        sseClients.values().forEach(emitter -> {
            try {
                emitter.send(SseEmitter.event()
                    .name(eventName)
                    .data(data));
            } catch (Exception e) {
                log.debug("SSE发送失败，将移除: {}", e.getMessage());
            }
        });
    }

    @PostMapping("/start")
    public Result<String> startListening() {
        if (isListening.get()) {
            return Result.success("已经在监听中");
        }

        if (!asrService.isModelLoaded()) {
            return Result.error(503, "ASR识别器未加载，无法启动监听");
        }

        try {
            AudioFormat probedFormat = new AudioFormat(44100f, 16, 1, true, false);
            DataLine.Info info = new DataLine.Info(TargetDataLine.class, probedFormat);

            if (!AudioSystem.isLineSupported(info)) {
                return Result.error(400, "不支持的音频格式");
            }

            mic = AudioSystem.getTargetDataLine(probedFormat);
            AudioFormat actualFormat = mic.getFormat();
            mic.open(actualFormat, BUFFER_SIZE * 2);
            micNativeSampleRate = (int) actualFormat.getSampleRate();
            mic.start();

            log.info("麦克风原生采样率: {} Hz", micNativeSampleRate);

            isListening.set(true);
            isAwakened.set(false);
            isSpeaking.set(false);
            isTtsPlaying.set(false);
            isAgentProcessing.set(false);
            cancelWakeTimer();

            listenThread = new Thread(() -> {
                byte[] buffer = new byte[BUFFER_SIZE * 2];
                ByteArrayOutputStream speechBuffer = new ByteArrayOutputStream();
                int silenceFrames = 0;
                int silenceThresholdFrames = (int) (TARGET_SAMPLE_RATE * 0.3 / BUFFER_SIZE);
                int maxSpeechFrames = (int) (TARGET_SAMPLE_RATE * MAX_AUDIO_BUFFER_MS / 1000.0 / BUFFER_SIZE);
                int frameCount = 0;

                log.info("麦克风监听线程已启动");

                while (isListening.get()) {
                    int bytesRead = mic.read(buffer, 0, buffer.length);
                    if (bytesRead > 0) {
                        byte[] chunk = new byte[bytesRead];
                        System.arraycopy(buffer, 0, chunk, 0, bytesRead);

                        float energy = computeEnergy(chunk, actualFormat.isBigEndian());
                        boolean hasVoice = energy > ENERGY_THRESHOLD;

                        if (hasVoice) {
                            silenceFrames = 0;
                            if (!isSpeaking.get() && !isTtsPlaying.get() && !isAgentProcessing.get()) {
                                isSpeaking.set(true);
                                speechBuffer.reset();
                                log.info("检测到语音活动");
                            }
                            if (!isTtsPlaying.get() && !isAgentProcessing.get()) {
                                speechBuffer.write(chunk, 0, bytesRead);
                                frameCount++;

                                if (frameCount >= maxSpeechFrames) {
                                    flushAudio(speechBuffer.toByteArray(), false);
                                    speechBuffer.reset();
                                    frameCount = 0;
                                    isSpeaking.set(false);
                                    silenceFrames = 0;
                                }
                            }
                        } else if (isSpeaking.get()) {
                            silenceFrames++;
                            if (!isTtsPlaying.get() && !isAgentProcessing.get()) {
                                speechBuffer.write(chunk, 0, bytesRead);

                                if (silenceFrames >= silenceThresholdFrames) {
                                    byte[] audioData = speechBuffer.toByteArray();
                                    speechBuffer.reset();
                                    frameCount = 0;
                                    isSpeaking.set(false);
                                    silenceFrames = 0;
                                    flushAudio(audioData, true);
                                }
                            } else {
                                speechBuffer.reset();
                                frameCount = 0;
                                isSpeaking.set(false);
                                silenceFrames = 0;
                            }
                        }
                    }
                }

                if (speechBuffer.size() > 0) {
                    flushAudio(speechBuffer.toByteArray(), false);
                }

                log.info("麦克风监听线程已退出");
            });
            listenThread.start();

            log.info("麦克风监听已启动");
            return Result.success("麦克风监听已启动");

        } catch (Exception e) {
            log.error("启动麦克风监听失败", e);
            return Result.error(500, "启动失败: " + e.getMessage());
        }
    }

    @PostMapping("/stop")
    public Result<String> stopListening() {
        if (!isListening.get()) {
            return Result.success("未在监听");
        }

        cancelWakeTimer();
        isListening.set(false);

        if (mic != null) {
            mic.stop();
            mic.close();
            mic = null;
        }

        if (listenThread != null) {
            listenThread.interrupt();
            listenThread = null;
        }

        log.info("麦克风监听已停止");
        return Result.success("麦克风监听已停止");
    }

    @PostMapping("/reset")
    public Result<String> resetAwakened() {
        cancelWakeTimer();
        isAwakened.set(false);
        conversationHistory.clear();
        return Result.success("唤醒状态已重置");
    }

    @GetMapping("/status")
    public Result<Map<String, Object>> getStatus() {
        return Result.success(Map.of(
            "listening", isListening.get(),
            "awakened", isAwakened.get(),
            "wakeWordLoaded", wakeWordService.isModelLoaded(),
            "asrLoaded", asrService.isModelLoaded()
        ));
    }

    private void startWakeTimer() {
        cancelWakeTimer();
        wakeRemainingMs = 5000L;
        scheduleNextTick();
        log.info("唤醒计时器已启动，剩余 {} ms", wakeRemainingMs);
    }

    private void scheduleNextTick() {
        wakeTimerFuture = timerScheduler.schedule(() -> {
            wakeRemainingMs -= 100L;
            if (wakeRemainingMs <= 0) {
                log.info("唤醒计时器到期，进入休眠");
                isAwakened.set(false);
                conversationHistory.clear();
                wakeRemainingMs = 5000L;
            } else {
                scheduleNextTick();
            }
        }, 100, TimeUnit.MILLISECONDS);
    }

    private void pauseWakeTimer() {
        if (wakeTimerFuture != null && !wakeTimerFuture.isDone()) {
            wakeTimerFuture.cancel(false);
            wakeTimerFuture = null;
            log.debug("唤醒计时器已暂停，剩余 {} ms", wakeRemainingMs);
        }
    }

    private void resumeWakeTimer() {
        if (isAwakened.get() && (wakeTimerFuture == null || wakeTimerFuture.isDone())) {
            scheduleNextTick();
            log.debug("唤醒计时器已恢复，剩余 {} ms", wakeRemainingMs);
        }
    }

    private void cancelWakeTimer() {
        if (wakeTimerFuture != null) {
            wakeTimerFuture.cancel(false);
            wakeTimerFuture = null;
        }
    }

    private void flushAudio(byte[] audioData, boolean isEndOfSpeech) {
        if (audioData == null || audioData.length < 1024) {
            return;
        }

        byte[] resampled = resample(audioData, micNativeSampleRate, TARGET_SAMPLE_RATE);

        if (isAwakened.get()) {
            String text = asrService.recognize(resampled);
            log.info("唤醒后识别文本: {}", text);

            if (text != null && !text.trim().isEmpty()) {
                broadcastToClients("user_text", Map.of("text", text, "type", "user"));
                conversationHistory.add(Map.of("role", "user", "content", text));
                isAgentProcessing.set(true);
                pauseWakeTimer();

                StringBuilder replyBuilder = new StringBuilder();
                agentService.stream(text, conversationHistory,
                    null,
                    chunk -> {
                        replyBuilder.append(chunk);
                        broadcastToClients("assistant_chunk", Map.of("chunk", chunk));
                    },
                    () -> {
                        String fullReply = replyBuilder.toString();
                        if (!fullReply.isEmpty()) {
                            log.info("智能体流式回复完成: {}", fullReply);
                            broadcastToClients("assistant_done", Map.of("text", fullReply, "type", "assistant"));
                            conversationHistory.add(Map.of("role", "assistant", "content", fullReply));
                            speakResponse(fullReply, this::startWakeTimer);
                        } else {
                            broadcastToClients("assistant_done", Map.of("text", "", "type", "empty"));
                            resumeWakeTimer();
                            isAgentProcessing.set(false);
                        }
                    },
                    error -> {
                        log.error("智能体流式调用失败: {}", error);
                        broadcastToClients("error", Map.of("message", error));
                        speakResponse("抱歉，智能体服务暂时不可用", this::startWakeTimer);
                    }
                );
            }
        } else {
            if (wakeWordService.isModelLoaded()) {
                boolean detected = wakeWordService.detect("server-mic", resampled);
                if (detected) {
                    log.info("检测到唤醒词!");
                    isAwakened.set(true);
                    isAgentProcessing.set(true);
                    broadcastToClients("wake_word", Map.of("detected", true));
                    speakResponse("你好，请问有什么需要帮助的？", this::startWakeTimer);
                }
            }
        }
    }

    private void speakResponse(String text, Runnable onComplete) {
        if (text == null || text.isEmpty()) {
            if (onComplete != null) {
                onComplete.run();
            }
            isAgentProcessing.set(false);
            return;
        }

        if (!ttsService.isModelLoaded()) {
            log.warn("TTS模型未加载，跳过语音播放");
            if (onComplete != null) {
                onComplete.run();
            }
            isAgentProcessing.set(false);
            return;
        }

        String cleanText = text
                .replaceAll("https?://\\S+", "")
                .replaceAll("[\\*\\#\\`\\>\\-\\!\\[\\]\\(\\)]", "")
                .replaceAll("\\s+", " ")
                .replaceAll("[\\x{1F600}-\\x{1F64F}\\x{1F300}-\\x{1F5FF}\\x{1F680}-\\x{1F6FF}\\x{1F1E0}-\\x{1F1FF}\\x{2600}-\\x{26FF}\\x{2700}-\\x{27BF}]", "")
                .trim();
        if (cleanText.isEmpty()) {
            log.warn("文本仅包含 emoji，跳过 TTS 播放");
            if (onComplete != null) {
                onComplete.run();
            }
            isAgentProcessing.set(false);
            return;
        }

        isTtsPlaying.set(true);
        try {
            byte[] audio = ttsService.synthesize(cleanText);
            log.info("TTS合成完成，音频大小: {} bytes，准备播放: {}", audio.length, cleanText);

            if (audio == null || audio.length < 100) {
                log.warn("TTS返回音频无效，大小: {} bytes，跳过播放", audio == null ? 0 : audio.length);
                return;
            }

            playAudio(audio);
        } catch (Exception e) {
            log.error("TTS播放失败: {}", e.getMessage());
        } finally {
            isTtsPlaying.set(false);
            if (onComplete != null) {
                onComplete.run();
            }
            isAgentProcessing.set(false);
        }
    }

    private void speakResponse(String text) {
        speakResponse(text, null);
    }

    private void playAudio(byte[] wavData) {
        isTtsPlaying.set(true);
        try (ByteArrayInputStream bais = new ByteArrayInputStream(wavData);
             AudioInputStream ais = AudioSystem.getAudioInputStream(bais)) {

            AudioFormat format = ais.getFormat();
            SourceDataLine.Info info = new SourceDataLine.Info(SourceDataLine.class, format);
            SourceDataLine line = (SourceDataLine) AudioSystem.getLine(info);

            line.open(format);
            line.start();

            byte[] buffer = new byte[4096];
            int bytesRead;
            while ((bytesRead = ais.read(buffer)) != -1) {
                line.write(buffer, 0, bytesRead);
            }

            line.drain();
            line.stop();
            line.close();
            log.info("TTS音频播放完成");
        } catch (Exception e) {
            log.error("TTS音频播放失败: {}", e.getMessage());
        } finally {
            isTtsPlaying.set(false);
        }
    }

    private byte[] resample(byte[] input, int fromRate, int toRate) {
        if (fromRate == toRate) {
            return input;
        }

        int shortsIn = input.length / 2;
        int shortsOut = (int) ((long) shortsIn * toRate / fromRate);
        if (shortsOut < 1) {
            shortsOut = 1;
        }

        float ratio = (float) shortsIn / shortsOut;
        byte[] output = new byte[shortsOut * 2];

        boolean bigEndian = false;
        for (int i = 0; i < shortsOut; i++) {
            float srcIndex = i * ratio;
            int s0 = (int) srcIndex;
            int s1 = Math.min(s0 + 1, shortsIn - 1);
            float t = srcIndex - s0;

            float sample0 = readShort(input, s0 * 2, bigEndian);
            float sample1 = readShort(input, s1 * 2, bigEndian);
            float interpolated = sample0 * (1 - t) + sample1 * t;

            writeShort(output, i * 2, (short) Math.max(-32768, Math.min(32767, interpolated)), bigEndian);
        }

        return output;
    }

    private float computeEnergy(byte[] chunk, boolean bigEndian) {
        float sum = 0;
        int count = chunk.length / 2;
        for (int i = 0; i < count; i++) {
            float s = readShort(chunk, i * 2, bigEndian);
            sum += s * s;
        }
        return (float) Math.sqrt(sum / count);
    }

    private float readShort(byte[] data, int offset, boolean bigEndian) {
        int b0 = data[offset] & 0xFF;
        int b1 = data[offset + 1] & 0xFF;
        int val = bigEndian ? (b0 << 8 | b1) : (b1 << 8 | b0);
        return (short) val;
    }

    private void writeShort(byte[] data, int offset, short val, boolean bigEndian) {
        if (bigEndian) {
            data[offset] = (byte) ((val >> 8) & 0xFF);
            data[offset + 1] = (byte) (val & 0xFF);
        } else {
            data[offset] = (byte) (val & 0xFF);
            data[offset + 1] = (byte) ((val >> 8) & 0xFF);
        }
    }
}
