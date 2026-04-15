package com.greenhouse.dto.response;

import lombok.Data;

@Data
public class DeviceListItemResponse {
    private String deviceId;
    private String name;
    private String deviceType;
    private String status;     // online 或 offline
    private String lastSeen;   // ISO 8601 格式时间
}