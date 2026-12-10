package com.greenhouse.websocket;

import com.greenhouse.service.AgentService;
import com.greenhouse.service.AsrService;
import com.greenhouse.service.TtsService;
import com.greenhouse.service.WakeWordService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.*;
import org.springframework.web.socket.handler.AbstractWebSocketHandler;

import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

@Component
public class VoiceWebSocketHandler extends AbstractWebSocketHandler {

    private static final Logger log = LoggerFactory.getLogger(VoiceWebSocketHandler.class);

    // 共享轻量级线程池，限制最大并发 ASR+TTS+计时任务数，降低内存占用
    private static final ExecutorService asrExecutor = Executors.newFixedThreadPool(2, r -> {
        Thread t = new Thread(r, "voice-asr-worker");
        t.setDaemon(true);
        return t;
    });
    private static final ExecutorService ttsExecutor = Executors.newFixedThreadPool(1, r -> {
        Thread t = new Thread(r, "voice-tts-worker");
        t.setDaemon(true);
        return t;
    });
    private static final ScheduledExecutorService sharedTimerScheduler = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread t = new Thread(r, "voice-wake-timer");
        t.setDaemon(true);
        return t;
    });

    private static final int TARGET_SAMPLE_RATE = 16000;
    private static final int SOURCE_SAMPLE_RATE = 44100;
    private static final float ENERGY_THRESHOLD = 100f;
    private static final float MAX_AUDIO_BUFFER_MS = 5000f;
    private static final int SILENCE_THRESHOLD_MS = 300;
    private static final int MIN_SPEECH_SAMPLES = 3200;
    private static final long WAKE_TIMEOUT_MS = 5000L;

    private final AsrService asrService;
    private final AgentService agentService;
    private final TtsService ttsService;
    private final WakeWordService wakeWordService;
    private final ObjectMapper objectMapper = new ObjectMapper();

    private final ConcurrentHashMap<String, VoiceSession> sessions = new ConcurrentHashMap<>();

    @Autowired
    public VoiceWebSocketHandler(AsrService asrService, AgentService agentService,
                                  TtsService ttsService, WakeWordService wakeWordService) {
        this.asrService = asrService;
        this.agentService = agentService;
        this.ttsService = ttsService;
        this.wakeWordService = wakeWordService;
    }

    @Override
    public void afterConnectionEstablished(WebSocketSession session) throws Exception {
        String sessionId = session.getId();
        sessions.put(sessionId, new VoiceSession(sessionId, session, this));

        if (wakeWordService.isModelLoaded()) {
            wakeWordService.createStream(sessionId);
        }

        sendText(session, "connected", Map.of(
                "status", "connected",
                "sessionId", sessionId,
                "wakeWordEnabled", wakeWordService.isModelLoaded(),
                "asrEnabled", asrService.isModelLoaded(),
                "ttsEnabled", ttsService.isModelLoaded()
        ));
        log.info("语音WebSocket连接已建立: {}", sessionId);
    }

    @Override
    protected void handleBinaryMessage(WebSocketSession session, BinaryMessage message) {
        VoiceSession voiceSession = sessions.get(session.getId());
        if (voiceSession == null) return;

        try {
            ByteBuffer buffer = message.getPayload();
            byte[] audioData = new byte[buffer.remaining()];
            buffer.get(audioData);
            voiceSession.processAudio(audioData);
        } catch (Exception e) {
            log.error("处理音频数据失败: {}", e.getMessage(), e);
        }
    }

    @Override
    protected void handleTextMessage(WebSocketSession session, TextMessage message) throws Exception {
        VoiceSession voiceSession = sessions.get(session.getId());
        if (voiceSession == null) return;

        String payload = message.getPayload();
        try {
            @SuppressWarnings("unchecked")
            Map<String, Object> data = objectMapper.readValue(payload, Map.class);
            String type = (String) data.get("type");

            if ("text".equals(type)) {
                String text = (String) data.get("text");
                if (text != null && !text.trim().isEmpty()) {
                    voiceSession.processTextCommand(text);
                }
            } else if ("reset".equals(type)) {
                voiceSession.reset();
            } else if ("wake".equals(type)) {
                voiceSession.triggerWake();
            } else if ("sleep".equals(type)) {
                voiceSession.sleep();
            }
        } catch (Exception e) {
            log.error("处理文本消息失败: {}", e.getMessage());
        }
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) throws Exception {
        String sessionId = session.getId();
        VoiceSession voiceSession = sessions.remove(sessionId);
        if (voiceSession != null) {
            voiceSession.close();
        }
        wakeWordService.destroyStream(sessionId);
        log.info("语音WebSocket连接已关闭: {} - {}", sessionId, status);
    }

    void sendText(WebSocketSession session, String eventType, Map<String, Object> data) {
        try {
            if (!session.isOpen()) return;
            String json = objectMapper.writeValueAsString(Map.of(
                    "event", eventType,
                    "data", data,
                    "timestamp", System.currentTimeMillis()
            ));
            session.sendMessage(new TextMessage(json));
        } catch (Exception e) {
            log.error("发送WebSocket消息失败: {}", e.getMessage());
        }
    }

    void sendBinary(WebSocketSession session, byte[] data) {
        try {
            if (!session.isOpen()) return;
            session.sendMessage(new BinaryMessage(ByteBuffer.wrap(data)));
        } catch (Exception e) {
            log.error("发送二进制消息失败: {}", e.getMessage());
        }
    }

    class VoiceSession {
        private final String sessionId;
        private final WebSocketSession session;
        private final VoiceWebSocketHandler handler;

        private final AtomicBoolean isAwakened = new AtomicBoolean(false);
        private final AtomicBoolean isProcessing = new AtomicBoolean(false);
        private final AtomicBoolean isSpeaking = new AtomicBoolean(false);
        private final AtomicBoolean isTimerPaused = new AtomicBoolean(true);

        private final AtomicInteger wakeRemainingMs = new AtomicInteger((int) WAKE_TIMEOUT_MS);
        private ScheduledFuture<?> wakeTimerFuture;

        private ByteArrayOutputStream speechBuffer = new ByteArrayOutputStream();
        private int silenceFrames = 0;
        private int speechFrames = 0;
        private int maxSpeechFrames;
        private int silenceThresholdFrames;
        private volatile boolean running = true;

        VoiceSession(String sessionId, WebSocketSession session, VoiceWebSocketHandler handler) {
            this.sessionId = sessionId;
            this.session = session;
            this.handler = handler;

            // 每帧 4096 样本 @ 44100Hz ≈ 92.9ms
            float msPerFrame = 4096f * 1000 / SOURCE_SAMPLE_RATE;
            this.maxSpeechFrames = (int) (MAX_AUDIO_BUFFER_MS / msPerFrame);
            this.silenceThresholdFrames = (int) (SILENCE_THRESHOLD_MS / msPerFrame);
        }

        void processAudio(byte[] rawAudio) {
            if (!running) return;

            // 请求智能体、等待回复、语音播报期间，不做任何音频处理
            if (isProcessing.get() || isSpeaking.get()) {
                return;
            }

            float energy = computeEnergy(rawAudio);
            sendText(session, "volume", Map.of(
                    "energy", (int) energy,
                    "rms", Math.min(1.0f, energy / 4000f),
                    "isSpeaking", energy > ENERGY_THRESHOLD
            ));

            if (isAwakened.get()) {
                processAsrMode(rawAudio, energy);
            } else {
                processWakeMode(rawAudio);
            }
        }

        private void processWakeMode(byte[] rawAudio) {
            byte[] samples16k = resample(rawAudio, SOURCE_SAMPLE_RATE, TARGET_SAMPLE_RATE);
            try {
                boolean detected = wakeWordService.detect(sessionId, samples16k);
                if (detected) {
                    triggerWake();
                }
            } catch (Exception e) {
                log.error("唤醒词检测失败: {}", e.getMessage());
            }
        }

        private void processAsrMode(byte[] rawAudio, float energy) {
            if (isProcessing.get()) return;

            if (energy > ENERGY_THRESHOLD) {
                silenceFrames = 0;
                speechFrames++;
                try {
                    speechBuffer.write(rawAudio);
                } catch (Exception e) {}

                if (speechFrames >= maxSpeechFrames) {
                    flushSpeech();
                }
            } else {
                if (speechFrames > 0) {
                    silenceFrames++;
                    try {
                        speechBuffer.write(rawAudio);
                    } catch (Exception e) {}

                    if (silenceFrames >= silenceThresholdFrames) {
                        flushSpeech();
                    }
                }
            }
        }

        private void flushSpeech() {
            if (speechFrames == 0) return;

            byte[] audioData = speechBuffer.toByteArray();
            speechBuffer = new ByteArrayOutputStream();
            speechFrames = 0;
            silenceFrames = 0;

            if (audioData.length < MIN_SPEECH_SAMPLES) {
                sendText(session, "user_text", Map.of("text", "", "empty", true));
                return;
            }

            isProcessing.set(true);
            pauseWakeTimer();
            sendText(session, "state", Map.of("state", "processing"));

            asrExecutor.execute(() -> {
                try {
                    byte[] samples16k = resample(audioData, SOURCE_SAMPLE_RATE, TARGET_SAMPLE_RATE);
                    String text = "";

                    if (asrService.isModelLoaded()) {
                        try {
                            text = asrService.recognize(samples16k);
                        } catch (Exception e) {
                            log.error("ASR识别失败: {}", e.getMessage());
                        }
                    } else {
                        log.warn("ASR模型未加载");
                    }

                    if (text != null && !text.trim().isEmpty()) {
                        sendText(session, "user_text", Map.of("text", text));
                        processWithAgent(text);
                    } else {
                        sendText(session, "user_text", Map.of("text", "", "empty", true));
                        isProcessing.set(false);
                        resumeWakeTimer();
                        sendText(session, "state", Map.of("state", "awake"));
                    }
                } catch (Exception e) {
                    log.error("ASR处理异常: {}", e.getMessage(), e);
                    sendText(session, "error", Map.of("message", "语音识别失败"));
                    isProcessing.set(false);
                    resumeWakeTimer();
                    sendText(session, "state", Map.of("state", "awake"));
                }
            });
        }

        private void processWithAgent(String text) {
            sendText(session, "assistant_start", Map.of());
            StringBuilder replyBuilder = new StringBuilder();

            agentService.stream(text, null, null,
                    chunk -> {
                        replyBuilder.append(chunk);
                        sendText(session, "assistant_chunk", Map.of("chunk", chunk, "text", chunk));
                    },
                    () -> {
                        String fullReply = replyBuilder.toString();
                        sendText(session, "assistant_done", Map.of("type", "assistant", "text", fullReply));
                        log.info("Agent流式回复完成: {}", fullReply);

                        if (fullReply != null && !fullReply.isEmpty()) {
                            speakResponse(fullReply, () -> {
                                isProcessing.set(false);
                                resumeWakeTimer();
                                sendText(session, "state", Map.of("state", "awake"));
                            });
                        } else {
                            isProcessing.set(false);
                            resumeWakeTimer();
                            sendText(session, "state", Map.of("state", "awake"));
                        }
                    },
                    error -> {
                        sendText(session, "error", Map.of("message", error));
                        isProcessing.set(false);
                        resumeWakeTimer();
                        sendText(session, "state", Map.of("state", "awake"));
                    }
            );
        }

        void processTextCommand(String text) {
            if (!running || isSpeaking.get()) return;
            sendText(session, "user_text", Map.of("text", "[文字] " + text));

            isAwakened.set(true);
            isProcessing.set(true);
            pauseWakeTimer();
            processWithAgent(text);
        }

        void triggerWake() {
            isAwakened.set(true);
            isProcessing.set(true);
            speechFrames = 0;
            silenceFrames = 0;
            speechBuffer = new ByteArrayOutputStream();

            sendText(session, "wake_word", Map.of("detected", true));
            sendText(session, "state", Map.of("state", "awake"));
            log.info("唤醒成功，切换到语音识别模式");

            speakResponse("你好，请问有什么需要帮助的？", () -> {
                isProcessing.set(false);
                isSpeaking.set(false);
                startWakeTimer();
                sendText(session, "state", Map.of("state", "awake"));
                log.info("唤醒回复完成，唤醒计时器已启动");
            });
        }

        void reset() {
            isAwakened.set(true);
            isProcessing.set(false);
            isSpeaking.set(false);
            startWakeTimer();
            sendText(session, "wake_word", Map.of("detected", true));
            sendText(session, "state", Map.of("state", "awake"));
        }

        void sleep() {
            cancelWakeTimer();
            isTimerPaused.set(true);
            isAwakened.set(false);
            isProcessing.set(false);
            sendText(session, "sleep", Map.of("reason", "manual"));
            sendText(session, "state", Map.of("state", "sleep"));
        }

        private void speakResponse(String text, Runnable onComplete) {
            if (text == null || text.isEmpty()) {
                if (onComplete != null) onComplete.run();
                return;
            }
            if (!ttsService.isModelLoaded()) {
                log.warn("TTS模型未加载");
                if (onComplete != null) onComplete.run();
                return;
            }

            isSpeaking.set(true);
            sendText(session, "state", Map.of("state", "speaking"));

            ttsExecutor.execute(() -> {
                try {
                    String cleanText = cleanTextForTts(text);
                    if (cleanText.isEmpty()) {
                        isSpeaking.set(false);
                        if (onComplete != null) onComplete.run();
                        return;
                    }

                    byte[] audio = ttsService.synthesize(cleanText);
                    if (audio != null && audio.length > 100) {
                        sendBinary(session, audio);
                        sendText(session, "tts_play", Map.of("playing", true, "size", audio.length));
                        log.info("TTS合成完成，已发送音频: {} bytes", audio.length);

                        // PCM 16-bit mono 22kHz: 每秒 44100 字节 (22050 * 2)
                        long playDurationMs = (audio.length * 1000L) / (ttsService.getSampleRate() * 2L);
                        sharedTimerScheduler.schedule(() -> {
                            if (isSpeaking.compareAndSet(true, false)) {
                                if (isAwakened.get()) {
                                    startWakeTimer();
                                }
                                sendText(session, "state", Map.of("state", isAwakened.get() ? "awake" : "sleep"));
                                if (onComplete != null) onComplete.run();
                                log.debug("TTS播放结束，唤醒计时器已恢复");
                            }
                        }, playDurationMs, TimeUnit.MILLISECONDS);
                    } else {
                        isSpeaking.set(false);
                        if (onComplete != null) onComplete.run();
                    }
                } catch (Exception e) {
                    log.error("TTS合成失败: {}", e.getMessage());
                    isSpeaking.set(false);
                    if (onComplete != null) onComplete.run();
                }
            });
        }

        private String cleanTextForTts(String text) {
            return text
                    .replaceAll("https?://\\S+", "")
                    .replaceAll("[\\*\\#\\`\\>\\-\\!\\[\\]\\(\\)]", "")
                    .replaceAll("\\s+", " ")
                    .replaceAll("[\\x{1F600}-\\x{1F64F}\\x{1F300}-\\x{1F5FF}\\x{1F680}-\\x{1F6FF}\\x{1F1E0}-\\x{1F1FF}\\x{2600}-\\x{26FF}\\x{2700}-\\x{27BF}]", "")
                    .trim();
        }

        private void startWakeTimer() {
            cancelWakeTimer();
            isTimerPaused.set(false);
            wakeRemainingMs.set((int) WAKE_TIMEOUT_MS);

            wakeTimerFuture = sharedTimerScheduler.scheduleAtFixedRate(() -> {
                if (!isTimerPaused.get()) {
                    int remaining = wakeRemainingMs.addAndGet(-100);
                    if (remaining <= 0) {
                        isTimerPaused.set(true);
                        isAwakened.set(false);
                        wakeRemainingMs.set((int) WAKE_TIMEOUT_MS);
                        sendText(session, "sleep", Map.of("reason", "timeout"));
                        sendText(session, "state", Map.of("state", "sleep"));
                        log.info("唤醒计时器到期，进入休眠");
                    }
                }
            }, 100, 100, TimeUnit.MILLISECONDS);

            log.debug("唤醒计时器已启动，剩余 {} ms", wakeRemainingMs.get());
        }

        private void pauseWakeTimer() {
            if (!isTimerPaused.get()) {
                isTimerPaused.set(true);
                log.debug("唤醒计时器已暂停，剩余 {} ms", wakeRemainingMs.get());
            }
        }

        private void resumeWakeTimer() {
            if (isTimerPaused.get() && isAwakened.get()) {
                startWakeTimer();
                log.debug("唤醒计时器已恢复");
            }
        }

        private void cancelWakeTimer() {
            if (wakeTimerFuture != null) {
                wakeTimerFuture.cancel(false);
                wakeTimerFuture = null;
            }
        }

        void close() {
            running = false;
            cancelWakeTimer();
        }

        private byte[] resample(byte[] input, int fromRate, int toRate) {
            if (input == null || input.length < 4) return input;

            int shortsIn = input.length / 2;
            if (shortsIn < 4) return input;

            int shortsOut = (int) ((long) shortsIn * toRate / fromRate);
            if (shortsOut < 4) shortsOut = 4;

            byte[] output = new byte[shortsOut * 2];

            for (int i = 0; i < shortsOut; i++) {
                float srcIndex = (float) i * shortsIn / shortsOut;
                int s0 = (int) srcIndex;
                int s1 = Math.min(s0 + 1, shortsIn - 1);
                float t = srcIndex - s0;

                float sample0 = readShortLE(input, s0 * 2);
                float sample1 = readShortLE(input, s1 * 2);
                float interpolated = sample0 + (sample1 - sample0) * t;

                short val = (short) Math.max(-32768, Math.min(32767, interpolated));
                output[i * 2] = (byte) (val & 0xFF);
                output[i * 2 + 1] = (byte) ((val >> 8) & 0xFF);
            }
            return output;
        }

        private float readShortLE(byte[] data, int offset) {
            if (offset + 1 >= data.length) return 0;
            int b0 = data[offset] & 0xFF;
            int b1 = data[offset + 1] & 0xFF;
            return (short) (b0 | (b1 << 8));
        }

        private float computeEnergy(byte[] chunk) {
            if (chunk == null || chunk.length < 2) return 0;
            float sum = 0;
            int count = chunk.length / 2;
            if (count == 0) return 0;
            for (int i = 0; i < count; i++) {
                float s = readShortLE(chunk, i * 2);
                sum += s * s;
            }
            return (float) Math.sqrt(sum / count);
        }
    }
}
