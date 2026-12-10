package com.greenhouse.service.impl;

import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONObject;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.greenhouse.dto.response.GreenhouseOverviewResponse;
import com.greenhouse.entity.DeviceBind;
import com.greenhouse.entity.DeviceData;
import com.greenhouse.entity.Greenhouse;
import com.greenhouse.entity.Warning;
import com.greenhouse.mapper.DeviceBindMapper;
import com.greenhouse.mapper.DeviceDataMapper;
import com.greenhouse.mapper.GreenhouseMapper;
import com.greenhouse.mapper.WarningMapper;
import com.greenhouse.service.GreenhouseOverviewService;
import com.greenhouse.util.DeviceTopicUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.*;

@Service
public class GreenhouseOverviewServiceImpl implements GreenhouseOverviewService {

    private final DeviceBindMapper deviceBindMapper;
    private final DeviceDataMapper deviceDataMapper;
    private final WarningMapper warningMapper;
    private final GreenhouseMapper greenhouseMapper;

    @Autowired
    public GreenhouseOverviewServiceImpl(DeviceBindMapper deviceBindMapper,
                                         DeviceDataMapper deviceDataMapper,
                                         WarningMapper warningMapper,
                                         GreenhouseMapper greenhouseMapper) {
        this.deviceBindMapper = deviceBindMapper;
        this.deviceDataMapper = deviceDataMapper;
        this.warningMapper = warningMapper;
        this.greenhouseMapper = greenhouseMapper;
    }

    @Override
    public List<GreenhouseOverviewResponse> getOverview() {
        Map<String, BindInfo> greenhouseMap = new LinkedHashMap<>();

        // 1. 优先读取大棚主表 (greenhouse)
        List<Greenhouse> ghList = greenhouseMapper != null
                ? greenhouseMapper.selectList(new LambdaQueryWrapper<Greenhouse>().orderByAsc(Greenhouse::getId))
                : Collections.emptyList();
        if (ghList != null) {
            for (Greenhouse gh : ghList) {
                if (StringUtils.hasText(gh.getGreenhouseId())) {
                    String displayName = StringUtils.hasText(gh.getName()) ? gh.getName() : gh.getGreenhouseId();
                    greenhouseMap.put(gh.getGreenhouseId(), new BindInfo(gh.getGreenhouseId(), displayName, null));
                }
            }
        }

        // 2. 合并 device_bind 绑定设备关系
        List<DeviceBind> bindList = deviceBindMapper.selectList(new LambdaQueryWrapper<>());
        if (bindList != null && !bindList.isEmpty()) {
            for (DeviceBind bind : bindList) {
                if (!StringUtils.hasText(bind.getGreenhouseId()) || !StringUtils.hasText(bind.getDeviceId())) {
                    continue;
                }
                String ghId = bind.getGreenhouseId();
                String normalizedDevice = DeviceTopicUtil.normalizeDeviceName(bind.getDeviceId());
                BindInfo existing = greenhouseMap.get(ghId);
                if (existing == null) {
                    String displayName = StringUtils.hasText(bind.getName()) ? bind.getName() : ghId;
                    greenhouseMap.put(ghId, new BindInfo(ghId, displayName, normalizedDevice));
                } else if (existing.getDeviceName() == null) {
                    existing.setDeviceName(normalizedDevice);
                }
            }
        }

        // 3. 回退逻辑：若主表和绑定表均为空，从 device_data 提取设备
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

        // 4. 组装各温室实时数据与未解决告警状态
        List<GreenhouseOverviewResponse> responseList = new ArrayList<>(greenhouseMap.size());
        for (BindInfo bindInfo : greenhouseMap.values()) {
            String greenhouseId = bindInfo.getGreenhouseId();
            String deviceName = bindInfo.getDeviceName();

            DeviceData latest = deviceDataMapper.selectOne(
                    new LambdaQueryWrapper<DeviceData>()
                            .eq(DeviceData::getGreenhouseId, greenhouseId)
                            .orderByDesc(DeviceData::getReceivedTime)
                            .last("LIMIT 1")
            );
            if (latest == null && StringUtils.hasText(deviceName)) {
                latest = deviceDataMapper.selectOne(
                        new LambdaQueryWrapper<DeviceData>()
                                .eq(DeviceData::getDeviceName, deviceName)
                                .orderByDesc(DeviceData::getReceivedTime)
                                .last("LIMIT 1")
                );
            }

            GreenhouseOverviewResponse.LatestData latestData = buildLatestData(latest);

            String deviceStatus = "offline";
            if (latest != null && latest.getReceivedTime() != null) {
                deviceStatus = latest.getReceivedTime().isAfter(LocalDateTime.now().minusMinutes(10)) ? "online" : "offline";
            }

            Long warningCount = warningMapper.selectCount(
                    new LambdaQueryWrapper<Warning>()
                            .eq(Warning::getDeviceName, greenhouseId)
                            .and(w -> w.isNull(Warning::getStatus).or().ne(Warning::getStatus, "resolved"))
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
        private String deviceName;

        BindInfo(String greenhouseId, String name, String deviceName) {
            this.greenhouseId = greenhouseId;
            this.name = name;
            this.deviceName = deviceName;
        }

        String getGreenhouseId() { return greenhouseId; }
        String getName() { return name; }
        String getDeviceName() { return deviceName; }
        void setDeviceName(String deviceName) { this.deviceName = deviceName; }
    }

    private GreenhouseOverviewResponse.LatestData buildLatestData(DeviceData latest) {
        if (latest == null || !StringUtils.hasText(latest.getContent())) {
            return null;
        }
        try {
            JSONObject jsonObject = JSON.parseObject(latest.getContent());
            JSONObject sensors = jsonObject.getJSONObject("sensors");
            JSONObject actuators = jsonObject.getJSONObject("actuators");

            return new GreenhouseOverviewResponse.LatestData(
                    sensors != null ? readNumber(sensors, "temperature") : null,
                    sensors != null ? readNumber(sensors, "humidity") : null,
                    sensors != null ? readNumber(sensors, "light") : null,
                    sensors != null ? readNumber(sensors, "soil_moisture") : null,
                    actuators != null ? boolToStatus(actuators.getBoolean("light")) : null,
                    actuators != null ? boolToStatus(actuators.getBoolean("fan")) : null,
                    actuators != null ? boolToStatus(actuators.getBoolean("pump")) : null,
                    actuators != null ? boolToStatus(actuators.getBoolean("curtain")) : null,
                    latest.getReceivedTime() == null ? null : latest.getReceivedTime().toInstant(ZoneOffset.UTC).toString()
            );
        } catch (Exception ignore) {
            return null;
        }
    }

    private Double readNumber(JSONObject obj, String key) {
        if (obj.getBigDecimal(key) != null) {
            return obj.getBigDecimal(key).doubleValue();
        }
        return null;
    }

    private String boolToStatus(Boolean value) {
        return Boolean.TRUE.equals(value) ? "ON" : "OFF";
    }
}
