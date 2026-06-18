package com.greenhouse.ai.vosk.dto.response;

import lombok.Data;

@Data
public class TtsResponse {
    private Integer audioLength;
    private String outputDir;
    private String fileName;

    public TtsResponse() {
    }

    public TtsResponse(Integer audioLength, String outputDir) {
        this.audioLength = audioLength;
        this.outputDir = outputDir;
    }

    public TtsResponse(Integer audioLength, String outputDir, String fileName) {
        this.audioLength = audioLength;
        this.outputDir = outputDir;
        this.fileName = fileName;
    }
}
