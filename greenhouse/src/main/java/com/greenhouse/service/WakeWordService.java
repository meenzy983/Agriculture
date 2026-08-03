package com.greenhouse.service;

public interface WakeWordService {

    String createStream(String sessionId);

    void destroyStream(String sessionId);

    boolean detect(String sessionId, byte[] audioData);

    void resetStream(String sessionId);

    boolean isListening();

    void setListening(boolean value);

    boolean isModelLoaded();

    void destroy();
}
