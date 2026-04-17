package com.greenhouse.service;

import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONObject;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.greenhouse.dto.response.GreenhouseOverviewResponse;
import com.greenhouse.entity.DeviceBind;
import com.greenhouse.entity.DeviceData;
import com.greenhouse.entity.Warning;
import com.greenhouse.mapper.DeviceBindMapper;
import com.greenhouse.mapper.DeviceDataMapper;
import com.greenhouse.mapper.WarningMapper;
import com.greenhouse.util.DeviceTopicUtil;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class GreenhouseOverviewService {

    private final DeviceBindMapper deviceBindMapper;
    private final DeviceDataMapper deviceDataMapper;
    private final WarningMapper warningMapper;

    public GreenhouseOverviewService(DeviceBindMapper deviceBindMapper,
                                     DeviceDataMapper deviceDataMapper,
                                     WarningMapper warningMapper) {
        this.deviceBindMapper = deviceBindMapper;
        this.deviceDataMapper = deviceDataMapper;
        this.warningMapper = warningMapper;
    }

    public List<GreenhouseOverviewResponse> getOverview() {
        Map<String, BindInfo> greenhouseMap = new LinkedHashMap<>();

        // 1. 从 device_bind 表获取所有绑定关系，按 greenhouseId 聚合
        List<DeviceBind> bindList = deviceBindMapper.selectList(new LambdaQueryWrapper<>());
        if (bindList != null && !bindList.isEmpty()) {
            // 过滤有效数据，按 greenhouseId 分组
            Map<String, List<DeviceBind>> groupByGreenhouse = bindList.stream()
                    .filter(bind -> StringUtils.hasText(bind.getGreenhouseId()) && StringUtils.hasText(bind.getDeviceId()))
                    .collect(Collectors.groupingBy(DeviceBind::getGreenhouseId));

            for (Map.Entry<String, List<DeviceBind>> entry : groupByGreenhouse.entrySet()) {
                String greenhouseId = entry.getKey();
                List<DeviceBind> devices = entry.getValue();
                // 取第一个设备作为代表（可按需调整策略：如按创建时间最早、或合并多设备数据）
                DeviceBind primary = devices.get(0);
                String displayName = StringUtils.hasText(primary.getName()) ? primary.getName() : greenhouseId;
                String deviceName = DeviceTopicUtil.normalizeDeviceName(primary.getDeviceId());
                greenhouseMap.putIfAbsent(greenhouseId, new BindInfo(greenhouseId, displayName, deviceName));
            }
        }

        // 2. 回退逻辑：如果 device_bind 表无有效数据，则从 device_data 表获取所有有数据的设备作为独立“温室”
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

        // 3. 遍历每个温室/设备，组装响应数据
        List<GreenhouseOverviewResponse> responseList = new ArrayList<>();
        for (BindInfo bindInfo : greenhouseMap.values()) {
            String greenhouseId = bindInfo.getGreenhouseId();
            String deviceName = bindInfo.getDeviceName();

            // 查询该设备最新一条数据
            LambdaQueryWrapper<DeviceData> latestWrapper = new LambdaQueryWrapper<>();
            latestWrapper.eq(DeviceData::getDeviceName, deviceName)
                    .orderByDesc(DeviceData::getReceivedTime)
                    .last("LIMIT 1");
            DeviceData latest = deviceDataMapper.selectOne(latestWrapper);

            // 构建最新数据对象
            GreenhouseOverviewResponse.LatestData latestData = buildLatestData(latest);

            // 判断设备在线状态（10分钟内有数据视为在线）
            String deviceStatus = "offline";
            if (latest != null && latest.getReceivedTime() != null) {
                deviceStatus = latest.getReceivedTime().isAfter(LocalDateTime.now().minusMinutes(10)) ? "online" : "offline";
            }

            // 统计告警数量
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

    // 内部类，用于临时存储温室标识信息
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

    // 构建最新设备数据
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
