package com.greenhouse.vosk.dto.request;

import javax.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class TtsRequest {

    @NotBlank(message = "文本内容不能为空")
    private String text;

    private Integer speakerId;
}
