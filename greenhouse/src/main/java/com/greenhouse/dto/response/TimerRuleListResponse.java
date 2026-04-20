package com.greenhouse.dto.response;

import lombok.Data;

@Data
public class TimerRuleListResponse {

    private String timerId;
    private String greenhouseId;
    private String greenhouseName;
    private String device;
    private Boolean action;
    private String executeTime;
    private Boolean enable;
    private String description;
    private String createTime;
}
