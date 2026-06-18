package com.greenhouse.iot;

import com.alibaba.fastjson2.JSONObject;
import com.greenhouse.entity.DeviceData;
import com.greenhouse.mapper.DeviceDataMapper;
import com.greenhouse.dashboard.DeviceBindService;
import com.greenhouse.common.util.DeviceTopicUtil;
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
public class DeviceDataIngestService {
    private final DeviceDataMapper deviceDataMapper;
    private final DeviceBindService deviceBindService;
    private final ApplicationEventPublisher eventPublisher;

    public DeviceDataIngestService(DeviceDataMapper deviceDataMapper,
                                    DeviceBindService deviceBindService,
                                    ApplicationEventPublisher eventPublisher) {
        this.deviceDataMapper = deviceDataMapper;
        this.deviceBindService = deviceBindService;
        this.eventPublisher = eventPublisher;
    }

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
                JSONObject sensorData = com.alibaba.fastjson2.JSON.parseObject(payload);
                eventPublisher.publishEvent(
                    new SensorDataEvent(this, greenhouseId, deviceName, sensorData, payload));
            } catch (Exception e) {
                log.error("解析传感器数据失败: {}", e.getMessage());
            }
        }
    }
}
