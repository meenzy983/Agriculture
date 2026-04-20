package com.greenhouse.modules.timer.dto;

import lombok.Data;

/**
 * 删除定时控制规则请求体。
 */
@Data
public class TimerDeleteRequest {

    private String timerId;
}
