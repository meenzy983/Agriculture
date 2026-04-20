package com.greenhouse.modules.threshold.dto;

import lombok.Data;

/**
 * 删除阈值告警规则请求体。
 */
@Data
public class ThresholdDeleteRequest {

    private String ruleId;
}
