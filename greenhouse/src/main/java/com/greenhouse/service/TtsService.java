package com.greenhouse.service;

public interface TtsService {

    byte[] synthesize(String text);

    byte[] synthesize(String text, Integer speakerId);

    byte[] synthesize(String text, Integer speakerId, boolean saveToFile);

    String getOutputDir();

    boolean isModelLoaded();

    int getSampleRate();
}
