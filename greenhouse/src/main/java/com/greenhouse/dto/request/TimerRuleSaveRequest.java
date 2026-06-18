package com.greenhouse.dto.request;

import lombok.Data;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

@Data
public class TimerRuleSaveRequest {
    private String timerId; // 新增时不传

    @NotBlank(message = "大棚ID不能为空")
    private String greenhouseId;

    @NotBlank(message = "控制设备不能为空")
    private String device;

    @NotNull(message = "设备动作不能为空")
    private Boolean action;

    @NotBlank(message = "执行时间不能为空")
    private String executeTime;

    @NotNull(message = "启用状态不能为空")
    private Boolean enable;

    private String description;
}