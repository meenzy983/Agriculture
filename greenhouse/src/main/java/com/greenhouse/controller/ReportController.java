package com.greenhouse.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.greenhouse.common.result.Result;
import com.greenhouse.entity.DeviceData;
import com.greenhouse.mapper.DeviceDataMapper;
import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONObject;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

@RestController
@RequestMapping("/api/report")
public class ReportController {

    @Autowired
    private DeviceDataMapper deviceDataMapper;

    @GetMapping("/summary")
    public Result<Map<String, Object>> summary(
            @RequestParam String greenhouseId,
            @RequestParam(defaultValue = "daily") String period) {
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime start;
        switch (period) {
            case "weekly": start = now.minusDays(7); break;
            case "monthly": start = now.minusDays(30); break;
            default: start = now.minusDays(1);
        }

        LambdaQueryWrapper<DeviceData> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(DeviceData::getGreenhouseId, greenhouseId);
        wrapper.ge(DeviceData::getReceivedTime, start);
        wrapper.le(DeviceData::getReceivedTime, now);
        List<DeviceData> data = deviceDataMapper.selectList(wrapper);

        Map<String, Object> result = new HashMap<>();
        result.put("period", period);
        result.put("startTime", start.format(DateTimeFormatter.ISO_DATE_TIME));
        result.put("endTime", now.format(DateTimeFormatter.ISO_DATE_TIME));
        result.put("totalRecords", data.size());

        if (!data.isEmpty()) {
            List<Double> temps = new ArrayList<>(), hums = new ArrayList<>(), lights = new ArrayList<>(), soils = new ArrayList<>();
            for (DeviceData d : data) {
                try {
                    if (d.getContent() == null) continue;
                    JSONObject json = JSON.parseObject(d.getContent());
                    JSONObject sensors = json.getJSONObject("sensors");
                    if (sensors == null) continue;
                    Number temp = sensors.getBigDecimal("temperature");
                    Number hum = sensors.getBigDecimal("humidity");
                    Number light = sensors.getBigDecimal("light");
                    Number soil = sensors.getBigDecimal("soil_moisture");
                    if (temp != null) temps.add(temp.doubleValue());
                    if (hum != null) hums.add(hum.doubleValue());
                    if (light != null) lights.add(light.doubleValue());
                    if (soil != null) soils.add(soil.doubleValue());
                } catch (Exception ignored) {}
            }
            result.put("temperature", stats(temps));
            result.put("humidity", stats(hums));
            result.put("light", stats(lights));
            result.put("soilMoisture", stats(soils));
        }
        return Result.success(result);
    }

    private Map<String, Object> stats(List<Double> values) {
        Map<String, Object> s = new HashMap<>();
        if (values.isEmpty()) { s.put("count", 0); return s; }
        s.put("count", values.size());
        s.put("min", Collections.min(values));
        s.put("max", Collections.max(values));
        double avg = values.stream().mapToDouble(v -> v).average().orElse(0);
        s.put("avg", Math.round(avg * 10) / 10.0);
        Collections.sort(values);
        s.put("median", values.get(values.size() / 2));
        return s;
    }
}
