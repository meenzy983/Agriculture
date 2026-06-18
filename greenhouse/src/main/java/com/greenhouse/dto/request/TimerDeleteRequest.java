package com.greenhouse.dto.request;

import lombok.Data;

import jakarta.validation.constraints.NotBlank;

@Data
public class TimerDeleteRequest {

    @NotBlank(message = "timerId不能为空")
    private String timerId;
}
