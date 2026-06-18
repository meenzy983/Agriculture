package com.greenhouse.dto.request;

import lombok.Data;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

@Data
public class ThresholdRuleSaveRequest {
    @NotBlank(message = "大棚ID不能为空")
    private String greenhouseId;

    @NotBlank(message = "监控指标不能为空")
    private String indicator;

    private Double minValue;
    private Double maxValue;

    @NotNull(message = "启用状态不能为空")
    private Boolean enable;

    private String ruleId;
}