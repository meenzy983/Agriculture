package com.greenhouse.service;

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

import com.greenhouse.service.greenhouse.DeviceBindService;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

@Service
public class SensorService {
    private final DeviceDataMapper deviceDataMapper;
    private final DeviceBindService deviceBindService;

    public SensorService(DeviceDataMapper deviceDataMapper, DeviceBindService deviceBindService) {
        this.deviceDataMapper = deviceDataMapper;
        this.deviceBindService = deviceBindService;
    }

    public Map<String, Object> getLatestSensorData(String greenhouseId) {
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
            return new LinkedHashMap<>(jsonObject);
        } catch (Exception ignore) {
            Map<String, Object> raw = new LinkedHashMap<>();
            raw.put("raw", latest.getContent());
            return raw;
        }
    }

    public List<HistoryDataPoint> getHistory(String greenhouseId, String startTime, String endTime, String interval) {
        if (StringUtils.hasText(interval) && !"hour".equalsIgnoreCase(interval)) {
            throw new IllegalArgumentException("error: interval 目前只支持 hour");
        }
        LocalDateTime start = parseIsoTime(startTime);
        LocalDateTime end = parseIsoTime(endTime);
        if (start.isAfter(end)) {
            throw new IllegalArgumentException("error: 开始时间不能晚于结束时间");
        }

        String deviceName = deviceBindService.resolveDeviceName(greenhouseId);
        LambdaQueryWrapper<DeviceData> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(DeviceData::getDeviceName, deviceName)
                .between(DeviceData::getReceivedTime, start, end)
                .orderByAsc(DeviceData::getReceivedTime);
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
            Instant bucketTime = item.getReceivedTime().toInstant(ZoneOffset.UTC).truncatedTo(ChronoUnit.HOURS);
            AggBucket bucket = bucketMap.computeIfAbsent(bucketTime, t -> new AggBucket());
            bucket.addTemp(readNumber(jsonObject, "Temperature", "temperature"));
            bucket.addHumidity(readNumber(jsonObject, "Humidity", "humidity"));
            bucket.addLuminance(readNumber(jsonObject, "Luminance", "luminance"));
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

    private Double readNumber(JSONObject obj, String... keys) {
        for (String key : keys) {
            if (obj.containsKey(key) && obj.getBigDecimal(key) != null) {
                return obj.getBigDecimal(key).doubleValue();
            }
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
