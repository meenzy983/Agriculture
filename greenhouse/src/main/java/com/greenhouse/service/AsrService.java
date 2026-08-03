package com.greenhouse.service;

public interface AsrService {

    String recognize(byte[] audioData);

    boolean isModelLoaded();

    void destroy();
}
