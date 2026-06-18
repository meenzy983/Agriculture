package com.greenhouse.ai.vosk.dto.response;

import lombok.AllArgsConstructor;
import lombok.Data;

@Data
@AllArgsConstructor
public class CommandResponse {
    private String action;
    private String device;
    private String result;
    private String speakText;
}
