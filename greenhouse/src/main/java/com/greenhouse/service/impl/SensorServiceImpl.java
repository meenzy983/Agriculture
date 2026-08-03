package com.greenhouse.service.impl;
import com.greenhouse.service.SensorService;

import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONObject;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.greenhouse.dto.response.HistoryDataPoint;
import com.greenhouse.entity.DeviceData;
import com.greenhouse.mapper.DeviceDataMapper;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.greenhouse.service.DeviceBindService;
import com.greenhouse.service.SensorTimescaleService;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

@Service
public class SensorServiceImpl implements SensorService {
    private final DeviceDataMapper deviceDataMapper;
    private final DeviceBindService deviceBindService;
    // 💡 Phase 2: TimescaleDB 历史查询
    private final SensorTimescaleService sensorTimescaleService;

    public SensorServiceImpl(DeviceDataMapper deviceDataMapper,
                         DeviceBindService deviceBindService,
                         SensorTimescaleService sensorTimescaleService) {
        this.deviceDataMapper = deviceDataMapper;
        this.deviceBindService = deviceBindService;
        this.sensorTimescaleService = sensorTimescaleService;
    }

    @Override
    public Map<String, Object> getLatestSensorData(String greenhouseId) {
        // 优先从 TimescaleDB 获取最新数据
        try {
            Map<String, Object> tsData = sensorTimescaleService.getLatest(greenhouseId);
            if (tsData != null && !tsData.isEmpty()) {
                Map<String, Object> result = new LinkedHashMap<>();
                result.put("Temperature", tsData.get("temperature"));
                result.put("Humidity", tsData.get("humidity"));
                result.put("Luminance", tsData.get("light"));
                result.put("SoilMoisture", tsData.get("soil_moisture"));
                result.put("LightStatus", boolToOnOff(tsData.get("light_status")));
                result.put("MotorStatus", boolToOnOff(tsData.get("fan_status")));
                result.put("PumpStatus", boolToOnOff(tsData.get("pump_status")));
                result.put("CurtainStatus", boolToOnOff(tsData.get("curtain_status")));
                result.put("device_id", tsData.get("device_id"));
                result.put("timestamp", tsData.get("time") != null ? tsData.get("time").toString() : null);
                return result;
            }
        } catch (Exception e) {
            // TimescaleDB 不可用时回退到 MySQL
        }

        // 回退：从 MySQL device_data 表获取
        String deviceName = deviceBindService.resolveDeviceName(greenhouseId);
        LambdaQueryWrapper<DeviceData> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(DeviceData::getDeviceName, deviceName)
                .orderByDesc(DeviceData::getReceivedTime)
                .last("LIMIT 1");
        DeviceData latest = deviceDataMapper.selectOne(wrapper);
        if (latest == null || !StringUtils.hasText(latest.getContent())) {
            return new LinkedHashMap<>();
        }
        try {
            JSONObject jsonObject = JSON.parseObject(latest.getContent());
            JSONObject sensors = jsonObject.getJSONObject("sensors");
            JSONObject actuators = jsonObject.getJSONObject("actuators");

            Map<String, Object> result = new LinkedHashMap<>();
            if (sensors != null) {
                result.put("Temperature", sensors.get("temperature"));
                result.put("Humidity", sensors.get("humidity"));
                result.put("Luminance", sensors.get("light"));
                result.put("SoilMoisture", sensors.get("soil_moisture"));
            }
            if (actuators != null) {
                result.put("LightStatus", boolToOnOff(actuators.getBoolean("light")));
                result.put("MotorStatus", boolToOnOff(actuators.getBoolean("fan")));
                result.put("PumpStatus", boolToOnOff(actuators.getBoolean("pump")));
                result.put("CurtainStatus", boolToOnOff(actuators.getBoolean("curtain")));
            }
            result.put("device_id", jsonObject.get("device_id"));
            result.put("timestamp", latest.getReceivedTime() != null ? latest.getReceivedTime().toString() : null);
            return result;
        } catch (Exception ignore) {
            Map<String, Object> raw = new LinkedHashMap<>();
            raw.put("raw", latest.getContent());
            return raw;
        }
    }

    @Override
    public List<HistoryDataPoint> getHistory(String greenhouseId, String startTime, String endTime, String interval) {
        LocalDateTime start = parseIsoTime(startTime);
        LocalDateTime end = parseIsoTime(endTime);
        if (start.isAfter(end)) {
            throw new IllegalArgumentException("error: 开始时间不能晚于结束时间");
        }

        // 优先从 TimescaleDB 查询（利用 time_bucket 聚合）
        try {
            return sensorTimescaleService.getHistory(greenhouseId, start, end, interval);
        } catch (Exception e) {
            // TimescaleDB 不可用时回退到 MySQL
        }

        // 回退：从 MySQL 手动聚合
        String deviceName = deviceBindService.resolveDeviceName(greenhouseId);
        LambdaQueryWrapper<DeviceData> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(DeviceData::getDeviceName, deviceName)
                .between(DeviceData::getReceivedTime, start, end)
                .orderByAsc(DeviceData::getReceivedTime)
                .last("LIMIT 10000");
        List<DeviceData> dataList = deviceDataMapper.selectList(wrapper);
        Map<Instant, AggBucket> bucketMap = new LinkedHashMap<>();
        for (DeviceData item : dataList) {
            if (!StringUtils.hasText(item.getContent()) || item.getReceivedTime() == null) {
                continue;
            }
            JSONObject jsonObject;
            try {
                jsonObject = JSON.parseObject(item.getContent());
            } catch (Exception ignore) {
                continue;
            }
            JSONObject sensors = jsonObject.getJSONObject("sensors");
            if (sensors == null) continue;
            Instant bucketTime = item.getReceivedTime().toInstant(ZoneOffset.UTC).truncatedTo(ChronoUnit.HOURS);
            AggBucket bucket = bucketMap.computeIfAbsent(bucketTime, t -> new AggBucket());
            bucket.addTemp(readNumber(sensors, "temperature"));
            bucket.addHumidity(readNumber(sensors, "humidity"));
            bucket.addLuminance(readNumber(sensors, "light"));
        }

        List<HistoryDataPoint> result = new ArrayList<>();
        for (Map.Entry<Instant, AggBucket> entry : bucketMap.entrySet()) {
            AggBucket b = entry.getValue();
            result.add(new HistoryDataPoint(
                    entry.getKey().toString(),
                    b.avgTemp(),
                    b.avgHumidity(),
                    b.avgLuminance()
            ));
        }
        return result;
    }

    private LocalDateTime parseIsoTime(String isoTime) {
        try {
            return OffsetDateTime.parse(isoTime).withOffsetSameInstant(ZoneOffset.UTC).toLocalDateTime();
        } catch (Exception e) {
            throw new IllegalArgumentException("error: 时间格式错误，需使用 ISO 8601");
        }
    }

    private String boolToOnOff(Object value) {
        if (value instanceof Boolean b) return b ? "ON" : "OFF";
        return null;
    }

    private Double readNumber(JSONObject obj, String key) {
        if (obj.containsKey(key) && obj.getBigDecimal(key) != null) {
            return obj.getBigDecimal(key).doubleValue();
        }
        return null;
    }

    private static class AggBucket {
        private BigDecimal tempSum = BigDecimal.ZERO;
        private BigDecimal humiditySum = BigDecimal.ZERO;
        private BigDecimal luminanceSum = BigDecimal.ZERO;
        private int tempCount = 0;
        private int humidityCount = 0;
        private int luminanceCount = 0;

        void addTemp(Double value) {
            if (value != null) {
                tempSum = tempSum.add(BigDecimal.valueOf(value));
                tempCount++;
            }
        }

        void addHumidity(Double value) {
            if (value != null) {
                humiditySum = humiditySum.add(BigDecimal.valueOf(value));
                humidityCount++;
            }
        }

        void addLuminance(Double value) {
            if (value != null) {
                luminanceSum = luminanceSum.add(BigDecimal.valueOf(value));
                luminanceCount++;
            }
        }

        Double avgTemp() {
            return tempCount == 0 ? null : tempSum.divide(BigDecimal.valueOf(tempCount), 2, RoundingMode.HALF_UP).doubleValue();
        }

        Double avgHumidity() {
            return humidityCount == 0 ? null : humiditySum.divide(BigDecimal.valueOf(humidityCount), 2, RoundingMode.HALF_UP).doubleValue();
        }

        Double avgLuminance() {
            return luminanceCount == 0 ? null : luminanceSum.divide(BigDecimal.valueOf(luminanceCount), 2, RoundingMode.HALF_UP).doubleValue();
        }
    }
}
