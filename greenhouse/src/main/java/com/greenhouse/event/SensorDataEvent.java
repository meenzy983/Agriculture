package com.greenhouse.event;

import com.alibaba.fastjson2.JSONObject;
import org.springframework.context.ApplicationEvent;

/** 传感器数据入库后发布的事件，驱动后续异步处理 */
public class SensorDataEvent extends ApplicationEvent {
    private final String greenhouseId;
    private final String deviceName;
    private final JSONObject sensorData;
    private final String rawPayload;

    public SensorDataEvent(Object source, String greenhouseId, String deviceName,
                           JSONObject sensorData, String rawPayload) {
        super(source);
        this.greenhouseId = greenhouseId;
        this.deviceName = deviceName;
        this.sensorData = sensorData;
        this.rawPayload = rawPayload;
    }

    public String greenhouseId() { return greenhouseId; }
    public String deviceName() { return deviceName; }
    public JSONObject sensorData() { return sensorData; }
    public String rawPayload() { return rawPayload; }
}
