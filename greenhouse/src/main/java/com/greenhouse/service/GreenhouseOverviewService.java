package com.greenhouse.service;

import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONObject;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.greenhouse.dto.response.GreenhouseOverviewResponse;
import com.greenhouse.entity.DeviceData;
import com.greenhouse.entity.Greenhouse;
import com.greenhouse.entity.Warning;
import com.greenhouse.mapper.DeviceDataMapper;
import com.greenhouse.mapper.GreenhouseMapper;
import com.greenhouse.mapper.WarningMapper;
import com.greenhouse.util.DeviceTopicUtil;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

@Service
public class GreenhouseOverviewService {
    private final GreenhouseMapper greenhouseMapper;
    private final DeviceDataMapper deviceDataMapper;
    private final WarningMapper warningMapper;

    public GreenhouseOverviewService(GreenhouseMapper greenhouseMapper,
                                     DeviceDataMapper deviceDataMapper,
                                     WarningMapper warningMapper) {
        this.greenhouseMapper = greenhouseMapper;
        this.deviceDataMapper = deviceDataMapper;
        this.warningMapper = warningMapper;
    }

    public List<GreenhouseOverviewResponse> getOverview() {
        Map<String, BindInfo> greenhouseMap = new LinkedHashMap<>();
        List<Greenhouse> greenhouseList = greenhouseMapper.selectList(new LambdaQueryWrapper<>());
        if (greenhouseList != null) {
            for (Greenhouse greenhouse : greenhouseList) {
                if (StringUtils.hasText(greenhouse.getGreenhouseId()) && StringUtils.hasText(greenhouse.getDeviceId())) {
                    greenhouseMap.putIfAbsent(
                            greenhouse.getGreenhouseId(),
                            new BindInfo(
                                    greenhouse.getGreenhouseId(),
                                    StringUtils.hasText(greenhouse.getName()) ? greenhouse.getName() : greenhouse.getGreenhouseId(),
                                    DeviceTopicUtil.normalizeDeviceName(greenhouse.getDeviceId())
                            )
                    );
                }
            }
        }

        if (greenhouseMap.isEmpty()) {
            List<Object> deviceNames = deviceDataMapper.selectObjs(
                    new LambdaQueryWrapper<DeviceData>().select(DeviceData::getDeviceName).groupBy(DeviceData::getDeviceName)
            );
            for (Object name : deviceNames) {
                if (name != null) {
                    String deviceName = String.valueOf(name);
                    greenhouseMap.put(deviceName, new BindInfo(deviceName, deviceName, deviceName));
                }
            }
        }

        List<GreenhouseOverviewResponse> responseList = new ArrayList<>();
        for (BindInfo bindInfo : greenhouseMap.values()) {
            String greenhouseId = bindInfo.getGreenhouseId();
            String deviceName = bindInfo.getDeviceName();
            LambdaQueryWrapper<DeviceData> latestWrapper = new LambdaQueryWrapper<>();
            latestWrapper.eq(DeviceData::getDeviceName, deviceName)
                    .orderByDesc(DeviceData::getReceivedTime)
                    .last("LIMIT 1");
            DeviceData latest = deviceDataMapper.selectOne(latestWrapper);
            GreenhouseOverviewResponse.LatestData latestData = buildLatestData(latest);

            String deviceStatus = "offline";
            if (latest != null && latest.getReceivedTime() != null) {
                deviceStatus = latest.getReceivedTime().isAfter(LocalDateTime.now().minusMinutes(10)) ? "online" : "offline";
            }
            Long warningCount = warningMapper.selectCount(
                    new LambdaQueryWrapper<Warning>().eq(Warning::getDeviceName, deviceName)
            );
            boolean hasWarning = warningCount != null && warningCount > 0;

            responseList.add(new GreenhouseOverviewResponse(
                    greenhouseId,
                    bindInfo.getName(),
                    latestData,
                    deviceStatus,
                    hasWarning
            ));
        }
        return responseList;
    }

    private static class BindInfo {
        private final String greenhouseId;
        private final String name;
        private final String deviceName;

        BindInfo(String greenhouseId, String name, String deviceName) {
            this.greenhouseId = greenhouseId;
            this.name = name;
            this.deviceName = deviceName;
        }

        String getGreenhouseId() {
            return greenhouseId;
        }

        String getName() {
            return name;
        }

        String getDeviceName() {
            return deviceName;
        }
    }

    private GreenhouseOverviewResponse.LatestData buildLatestData(DeviceData latest) {
        if (latest == null || !StringUtils.hasText(latest.getContent())) {
            return null;
        }
        try {
            JSONObject jsonObject = JSON.parseObject(latest.getContent());
            return new GreenhouseOverviewResponse.LatestData(
                    readNumber(jsonObject, "Temperature", "temperature"),
                    readNumber(jsonObject, "Humidity", "humidity"),
                    readNumber(jsonObject, "Luminance", "luminance"),
                    readString(jsonObject, "LightStatus", "lightStatus"),
                    readString(jsonObject, "MotorStatus", "motorStatus"),
                    latest.getReceivedTime() == null ? null : latest.getReceivedTime().toInstant(ZoneOffset.UTC).toString()
            );
        } catch (Exception ignore) {
            return null;
        }
    }

    private Double readNumber(JSONObject obj, String key1, String key2) {
        if (obj.getBigDecimal(key1) != null) {
            return obj.getBigDecimal(key1).doubleValue();
        }
        if (obj.getBigDecimal(key2) != null) {
            return obj.getBigDecimal(key2).doubleValue();
        }
        return null;
    }

    private String readString(JSONObject obj, String key1, String key2) {
        if (StringUtils.hasText(obj.getString(key1))) {
            return obj.getString(key1);
        }
        if (StringUtils.hasText(obj.getString(key2))) {
            return obj.getString(key2);
        }
        return null;
    }
}
