package com.greenhouse.dto.response;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class GreenhouseOverviewResponse {
    private String greenhouseId;
    private String name;
    private LatestData latestData;
    private String deviceStatus;
    private Boolean hasWarning;

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class LatestData {
        private Double temperature;
        private Double humidity;
        private Double luminance;
        private String lightStatus;
        private String motorStatus;
        private String timestamp;
    }
}
