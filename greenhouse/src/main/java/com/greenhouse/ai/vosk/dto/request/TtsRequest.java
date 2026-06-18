package com.greenhouse.ai.vosk.dto.request;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class TtsRequest {

    @NotBlank(message = "文本内容不能为空")
    private String text;

    private Integer speakerId;
}
