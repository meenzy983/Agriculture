package com.greenhouse.dto.request;

import lombok.Data;

import javax.validation.constraints.NotBlank;

@Data
public class ThresholdDeleteRequest {

    @NotBlank(message = "ruleId不能为空")
    private String ruleId;
}
