package com.greenhouse.dto.request;

import lombok.Data;
import jakarta.validation.constraints.NotBlank;

@Data
public class DeviceBindRequest {
    @NotBlank(message = "设备ID不能为空")
    private String deviceId;

    @NotBlank(message = "大棚ID不能为空")
    private String greenhouseId;

    @NotBlank(message = "设备类型不能为空")
    private String deviceType;

    @NotBlank(message = "设备名称不能为空")
    private String name;
}