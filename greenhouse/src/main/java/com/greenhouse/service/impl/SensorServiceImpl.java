package com.greenhouse.service.impl;

import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONObject;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.greenhouse.dto.response.HistoryDataPoint;
import com.greenhouse.entity.DeviceData;
import com.greenhouse.mapper.DeviceDataMapper;
import com.greenhouse.service.CacheService;
import com.greenhouse.service.DeviceBindService;
import com.greenhouse.service.SensorService;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;

/**
 * 传感器数据查询与历史聚合服务（单 MySQL + Redis 缓存收敛架构）。
 */
@Service
public class SensorServiceImpl implements SensorService {

    private static final DateTimeFormatter BUCKET_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final DeviceDataMapper deviceDataMapper;
    private final DeviceBindService deviceBindService;
    private final CacheService cacheService;

    public SensorServiceImpl(DeviceDataMapper deviceDataMapper,
                             DeviceBindService deviceBindService,
                             CacheService cacheService) {
        this.deviceDataMapper = deviceDataMapper;
        this.deviceBindService = deviceBindService;
        this.cacheService = cacheService;
    }

    @Override
    @SuppressWarnings("unchecked")
    public Map<String, Object> getLatestSensorData(String greenhouseId) {
        // 1. 优先命中 Redis 实时缓存（由 AlarmChecker 在 MQTT 入库时异步更新，TTL 5s）
        Optional<Object> cached = cacheService.get(cacheService.sensorKey(greenhouseId));
        if (cached.isPresent() && cached.get() instanceof Map<?, ?> map && !map.isEmpty()) {
            Map<String, Object> copy = new LinkedHashMap<>();
            map.forEach((k, v) -> copy.put(String.valueOf(k), v));
            if (copy.containsKey("Temperature") || copy.containsKey("Humidity")) {
                return copy;
            }
        }

        // 2. 回源 MySQL device_data 表（优先按 greenhouse_id 索引查询，兼容按 device_name 回退）
        DeviceData latest = deviceDataMapper.selectOne(
                new LambdaQueryWrapper<DeviceData>()
                        .eq(DeviceData::getGreenhouseId, greenhouseId)
                        .orderByDesc(DeviceData::getReceivedTime)
                        .last("LIMIT 1")
        );
        if (latest == null) {
            String deviceName = deviceBindService.resolveDeviceName(greenhouseId);
            if (StringUtils.hasText(deviceName)) {
                latest = deviceDataMapper.selectOne(
                        new LambdaQueryWrapper<DeviceData>()
                                .eq(DeviceData::getDeviceName, deviceName)
                                .orderByDesc(DeviceData::getReceivedTime)
                                .last("LIMIT 1")
                );
            }
        }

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
            result.put("timestamp", latest.getReceivedTime() != null ? latest.getReceivedTime().format(BUCKET_FMT) : null);

            cacheService.put(cacheService.sensorKey(greenhouseId), result, cacheService.sensorTtl());
            return result;
        } catch (Exception ignore) {
            Map<String, Object> raw = new LinkedHashMap<>();
            raw.put("raw", latest.getContent());
            return raw;
        }
    }

    @Override
    public List<HistoryDataPoint> getHistory(String greenhouseId, String startTime, String endTime, String interval) {
        LocalDateTime start = parseFlexibleTime(startTime);
        LocalDateTime end = parseFlexibleTime(endTime);
        if (start.isAfter(end)) {
            throw new IllegalArgumentException("error: 开始时间不能晚于结束时间");
        }

        long bucketSeconds = resolveBucketSeconds(interval);
        String deviceName = deviceBindService.resolveDeviceName(greenhouseId);

        LambdaQueryWrapper<DeviceData> wrapper = new LambdaQueryWrapper<>();
        if (StringUtils.hasText(deviceName) && !deviceName.equals(greenhouseId)) {
            wrapper.and(w -> w.eq(DeviceData::getGreenhouseId, greenhouseId)
                              .or()
                              .eq(DeviceData::getDeviceName, deviceName));
        } else {
            wrapper.eq(DeviceData::getGreenhouseId, greenhouseId);
        }
        wrapper.between(DeviceData::getReceivedTime, start, end)
                .orderByAsc(DeviceData::getReceivedTime)
                .last("LIMIT 15000");

        List<DeviceData> dataList = deviceDataMapper.selectList(wrapper);
        Map<Long, AggBucket> bucketMap = new TreeMap<>();
        ZoneOffset offset = OffsetDateTime.now().getOffset();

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
            JSONObject sensors = jsonObject != null ? jsonObject.getJSONObject("sensors") : null;
            if (sensors == null) continue;

            long epochSec = item.getReceivedTime().toEpochSecond(offset);
            long alignedEpoch = (epochSec / bucketSeconds) * bucketSeconds;

            AggBucket bucket = bucketMap.computeIfAbsent(alignedEpoch, t -> new AggBucket());
            bucket.addTemp(readNumber(sensors, "temperature"));
            bucket.addHumidity(readNumber(sensors, "humidity"));
            bucket.addLight(readNumber(sensors, "light"));
            bucket.addSoil(readNumber(sensors, "soil_moisture"));
        }

        List<HistoryDataPoint> result = new ArrayList<>(bucketMap.size());
        for (Map.Entry<Long, AggBucket> entry : bucketMap.entrySet()) {
            AggBucket b = entry.getValue();
            LocalDateTime bucketDt = LocalDateTime.ofEpochSecond(entry.getKey(), 0, offset);
            HistoryDataPoint point = new HistoryDataPoint();
            point.setTime(bucketDt.format(BUCKET_FMT));
            point.setAvgTemperature(b.avgTemp());
            point.setAvgHumidity(b.avgHumidity());
            Double light = b.avgLight();
            point.setAvgLight(light);
            point.setAvgLuminance(light);
            point.setAvgSoilMoisture(b.avgSoil());
            result.add(point);
        }
        return result;
    }

    private long resolveBucketSeconds(String interval) {
        if (interval == null) return 3600L;
        return switch (interval.toLowerCase()) {
            case "1m" -> 60L;
            case "5m" -> 300L;
            case "15m" -> 900L;
            case "30m" -> 1800L;
            case "day" -> 86400L;
            case "week" -> 604800L;
            default -> 3600L;
        };
    }

    /**
     * 兼容 ISO 8601 (带 Z 或时区偏移)、HTML datetime-local (yyyy-MM-ddTHH:mm) 以及标准 yyyy-MM-dd HH:mm:ss。
     * 注意数据库 received_time 以服务器本地时区写入，带时区的 ISO 时间统一换算为系统本地时区。
     */
    private LocalDateTime parseFlexibleTime(String raw) {
        if (!StringUtils.hasText(raw)) {
            throw new IllegalArgumentException("error: 时间参数不能为空");
        }
        String trimmed = raw.trim();
        try {
            return OffsetDateTime.parse(trimmed)
                    .atZoneSameInstant(ZoneId.systemDefault())
                    .toLocalDateTime();
        } catch (Exception ignored) {
        }
        try {
            return LocalDateTime.parse(trimmed);
        } catch (Exception ignored) {
        }
        try {
            return LocalDateTime.parse(trimmed.replace(' ', 'T'));
        } catch (Exception e) {
            throw new IllegalArgumentException("error: 时间格式错误，请使用 ISO 8601 或 yyyy-MM-dd HH:mm:ss");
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
        private BigDecimal lightSum = BigDecimal.ZERO;
        private BigDecimal soilSum = BigDecimal.ZERO;
        private int tempCount = 0;
        private int humidityCount = 0;
        private int lightCount = 0;
        private int soilCount = 0;

        void addTemp(Double value) {
            if (value != null) { tempSum = tempSum.add(BigDecimal.valueOf(value)); tempCount++; }
        }
        void addHumidity(Double value) {
            if (value != null) { humiditySum = humiditySum.add(BigDecimal.valueOf(value)); humidityCount++; }
        }
        void addLight(Double value) {
            if (value != null) { lightSum = lightSum.add(BigDecimal.valueOf(value)); lightCount++; }
        }
        void addSoil(Double value) {
            if (value != null) { soilSum = soilSum.add(BigDecimal.valueOf(value)); soilCount++; }
        }

        Double avgTemp() {
            return tempCount == 0 ? null : tempSum.divide(BigDecimal.valueOf(tempCount), 2, RoundingMode.HALF_UP).doubleValue();
        }
        Double avgHumidity() {
            return humidityCount == 0 ? null : humiditySum.divide(BigDecimal.valueOf(humidityCount), 2, RoundingMode.HALF_UP).doubleValue();
        }
        Double avgLight() {
            return lightCount == 0 ? null : lightSum.divide(BigDecimal.valueOf(lightCount), 1, RoundingMode.HALF_UP).doubleValue();
        }
        Double avgSoil() {
            return soilCount == 0 ? null : soilSum.divide(BigDecimal.valueOf(soilCount), 2, RoundingMode.HALF_UP).doubleValue();
        }
    }
}
