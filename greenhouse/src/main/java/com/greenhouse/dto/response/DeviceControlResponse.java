package com.greenhouse.dto.response;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class DeviceControlResponse {
    private String greenhouseId;
    private String device;
    private Boolean turnOn;
    private String mqtt_response; // 实际发送给硬件的 MQTT 载荷
}