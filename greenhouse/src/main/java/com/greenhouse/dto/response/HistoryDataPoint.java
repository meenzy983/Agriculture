package com.greenhouse.dto.response;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
public class HistoryDataPoint {
    private String time;

    @JsonProperty("avg_temperature")
    private Double avgTemperature;

    @JsonProperty("avg_humidity")
    private Double avgHumidity;

    @JsonProperty("avg_light")
    private Double avgLight;

    @JsonProperty("avg_soil_moisture")
    private Double avgSoilMoisture;

    /** @deprecated retained for frontend compatibility, use avgLight instead */
    @JsonProperty("avg_luminance")
    private Double avgLuminance;

    /** Backward-compatible constructor (time + temperature + humidity + luminance) */
    public HistoryDataPoint(String time, Double avgTemperature, Double avgHumidity, Double avgLuminance) {
        this.time = time;
        this.avgTemperature = avgTemperature;
        this.avgHumidity = avgHumidity;
        this.avgLuminance = avgLuminance;
    }

    // Convenience setters for TimescaleDB service
    public void setTemperature(Double v)  { this.avgTemperature = v; }
    public void setHumidity(Double v)     { this.avgHumidity = v; }
    public void setLight(Double v)        { this.avgLight = v; }
    public void setSoilMoisture(Double v) { this.avgSoilMoisture = v; }
}
