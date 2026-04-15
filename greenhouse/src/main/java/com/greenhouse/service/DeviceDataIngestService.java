package com.greenhouse.service;

import com.greenhouse.entity.DeviceData;
import com.greenhouse.mapper.DeviceDataMapper;
import com.greenhouse.util.DeviceTopicUtil;
import java.time.LocalDateTime;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

@Service
public class DeviceDataIngestService {
    private final DeviceDataMapper deviceDataMapper;

    public DeviceDataIngestService(DeviceDataMapper deviceDataMapper) {
        this.deviceDataMapper = deviceDataMapper;
    }

    public void ingest(String topic, String payload) {
        String deviceName = DeviceTopicUtil.extractDeviceNameFromDataTopic(topic);
        if (!StringUtils.hasText(deviceName) || !StringUtils.hasText(payload)) {
            return;
        }
        DeviceData deviceData = new DeviceData();
        deviceData.setDeviceName(deviceName);
        deviceData.setContent(payload);
        deviceData.setReceivedTime(LocalDateTime.now());
        deviceDataMapper.insert(deviceData);
    }
}
