package com.greenhouse.dto.response;

import com.fasterxml.jackson.annotation.JsonProperty;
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

    @JsonProperty("mqtt_response")
    private String mqttResponse;
}
