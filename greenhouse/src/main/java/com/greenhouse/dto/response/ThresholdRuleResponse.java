package com.greenhouse.dto.response;

import lombok.Data;
import java.time.ZonedDateTime;

@Data
public class ThresholdRuleResponse {
    private String ruleId;
    private String greenhouseId;
    private String indicator;
    private Double minValue;
    private Double maxValue;
    private Boolean enable;
    private ZonedDateTime updateTime;
}