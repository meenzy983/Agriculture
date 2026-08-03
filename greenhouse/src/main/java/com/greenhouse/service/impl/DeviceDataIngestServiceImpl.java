package com.greenhouse.service.impl;
import com.greenhouse.service.DeviceDataIngestService;

import com.alibaba.fastjson2.JSONObject;
import com.greenhouse.entity.DeviceData;
import com.greenhouse.event.SensorDataEvent;
import com.greenhouse.mapper.DeviceDataMapper;
import com.greenhouse.service.DeviceBindService;
import com.greenhouse.util.DeviceTopicUtil;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;

/**
 * 传感器数据入库 + 发布 SensorDataEvent 驱动后续异步处理。
 * 只做一件事：落 MySQL。其余全部通过事件解耦。
 */
@Slf4j
@Service("deviceDataIngestService")
public class DeviceDataIngestServiceImpl implements DeviceDataIngestService {
    private final DeviceDataMapper deviceDataMapper;
    private final DeviceBindService deviceBindService;
    private final ApplicationEventPublisher eventPublisher;

    public DeviceDataIngestServiceImpl(DeviceDataMapper deviceDataMapper,
                                    DeviceBindService deviceBindService,
                                    ApplicationEventPublisher eventPublisher) {
        this.deviceDataMapper = deviceDataMapper;
        this.deviceBindService = deviceBindService;
        this.eventPublisher = eventPublisher;
    }

    @Override
    public void ingest(String topic, String payload) {
        String deviceName = DeviceTopicUtil.extractDeviceNameFromDataTopic(topic);
        if (!StringUtils.hasText(deviceName) || !StringUtils.hasText(payload)) return;

        String greenhouseId = deviceBindService.queryGreenhouseId(deviceName);

        // 同步落 MySQL
        DeviceData deviceData = new DeviceData();
        deviceData.setGreenhouseId(greenhouseId);
        deviceData.setDeviceName(deviceName);
        deviceData.setContent(payload);
        deviceData.setReceivedTime(LocalDateTime.now());
        deviceDataMapper.insert(deviceData);

        // 发布事件 → 异步 TimescaleDB + 告警 + 联动
        if (StringUtils.hasText(greenhouseId)) {
            try {
                JSONObject parsed = com.alibaba.fastjson2.JSON.parseObject(payload);
                if (parsed == null) {
                    log.warn("传感器数据不是合法的 JSON 对象，已忽略: {}", payload);
                    return;
                }
                // 展平为扁平结构，供联动规则引擎 / 阈值告警直接读取（与 WebSocket 推送格式一致）
                JSONObject sensorData = flattenSensorData(parsed);
                eventPublisher.publishEvent(
                    new SensorDataEvent(this, greenhouseId, deviceName, sensorData, payload));
            } catch (Exception e) {
                log.error("解析传感器数据失败: {}", e.getMessage());
            }
        }
    }

    /**
     * 将设备上报的 {sensors:{...},actuators:{...}} 嵌套报文展平为
     * {Temperature, Humidity, Luminance, SoilMoisture, LightStatus, MotorStatus, ...} 扁平结构。
     */
    private JSONObject flattenSensorData(JSONObject payload) {
        JSONObject flat = new JSONObject();
        JSONObject sensors = payload.getJSONObject("sensors");
        JSONObject actuators = payload.getJSONObject("actuators");
        if (sensors != null) {
            flat.put("Temperature", sensors.get("temperature"));
            flat.put("Humidity", sensors.get("humidity"));
            flat.put("Luminance", sensors.get("light"));
            flat.put("SoilMoisture", sensors.get("soil_moisture"));
        }
        if (actuators != null) {
            flat.put("LightStatus", boolToStatus(actuators.get("light")));
            flat.put("MotorStatus", boolToStatus(actuators.get("fan")));
            flat.put("PumpStatus", boolToStatus(actuators.get("pump")));
            flat.put("CurtainStatus", boolToStatus(actuators.get("curtain")));
        }
        flat.put("device_id", payload.get("device_id"));
        return flat;
    }

    private String boolToStatus(Object value) {
        if (value instanceof Boolean b) return b ? "ON" : "OFF";
        return null;
    }
}
