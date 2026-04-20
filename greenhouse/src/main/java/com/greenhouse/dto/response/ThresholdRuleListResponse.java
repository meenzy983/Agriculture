package com.greenhouse.dto.response;

import lombok.Data;

@Data
public class ThresholdRuleListResponse {

    private String ruleId;
    private String greenhouseId;
    private String greenhouseName;
    private String indicator;
    private Double minValue;
    private Double maxValue;
    private Boolean enable;
    private String updateTime;
}
