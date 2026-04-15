package com.greenhouse.dto.response;

import lombok.Data;
import java.time.ZonedDateTime;

@Data
public class TimerRuleResponse {
    private String timerId;
    private String greenhouseId;
    private String device;
    private Boolean action;
    private String executeTime;
    private Boolean enable;
    private String description;
    private ZonedDateTime createTime; // ISO 8601 格式
}