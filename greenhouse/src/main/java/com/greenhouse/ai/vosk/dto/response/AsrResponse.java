package com.greenhouse.ai.vosk.dto.response;

import lombok.Data;

@Data
public class AsrResponse {
    private String text;

    public AsrResponse() {
    }

    public AsrResponse(String text) {
        this.text = text;
    }
}
