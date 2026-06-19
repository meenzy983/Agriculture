package com.greenhouse.dashboard;

import com.greenhouse.common.result.Result;
import com.greenhouse.dto.request.SensorRequestDto;
import com.greenhouse.dto.response.HistoryDataPoint;
import com.greenhouse.dashboard.SensorService;
import com.greenhouse.entity.DeviceData;
import com.greenhouse.mapper.DeviceDataMapper;
import com.greenhouse.dashboard.DeviceBindService;
import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONObject;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.io.PrintWriter;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/sensor")
@Tag(name = "传感器数据", description = "传感器数据查询接口")
public class SensorController {
    private final SensorService sensorService;

    @Autowired
    private DeviceDataMapper deviceDataMapper;

    @Autowired
    private DeviceBindService deviceBindService;

    public SensorController(SensorService sensorService) {
        this.sensorService = sensorService;
    }

    @PostMapping("/request")
    @Operation(summary = "获取最新传感器数据", description = "根据大棚ID获取最新的传感器数据（温度、湿度、光照、土壤湿度）")
    public Result<Map<String, Object>> requestLatest(@RequestBody SensorRequestDto request) {
        try {
            if (request == null || !StringUtils.hasText(request.getGreenhouseId())) {
                return Result.error(400, "error: 无效的大棚ID");
            }
            if (!"request_data".equals(request.getAction())) {
                return Result.error(400, "error: action 必须为 request_data");
            }
            Map<String, Object> data = sensorService.getLatestSensorData(request.getGreenhouseId());
            return Result.success("success", data);
        } catch (Exception e) {
            return Result.error(500, e.getMessage());
        }
    }

    @GetMapping("/history")
    @Operation(summary = "查询历史传感器数据", description = "查询指定时间范围内的历史传感器数据")
    public Result<List<HistoryDataPoint>> history(
            @Parameter(description = "大棚ID", required = true) @RequestParam("greenhouseId") String greenhouseId,
            @Parameter(description = "开始时间 (yyyy-MM-dd HH:mm:ss)", required = true) @RequestParam("startTime") String startTime,
            @Parameter(description = "结束时间 (yyyy-MM-dd HH:mm:ss)", required = true) @RequestParam("endTime") String endTime,
            @Parameter(description = "时间间隔 (hour/day/week)", required = false) @RequestParam(value = "interval", required = false, defaultValue = "hour") String interval) {
        try {
            List<HistoryDataPoint> data = sensorService.getHistory(greenhouseId, startTime, endTime, interval);
            return Result.success("success", data);
        } catch (Exception e) {
            return Result.error(500, e.getMessage());
        }
    }

    @GetMapping("/export")
    @Operation(summary = "导出传感器数据", description = "导出指定时间范围内的传感器数据为CSV文件")
    public void export(
            @Parameter(description = "大棚ID", required = true) @RequestParam("greenhouseId") String greenhouseId,
            @Parameter(description = "开始时间 (ISO 8601)", required = true) @RequestParam("startTime") String startTime,
            @Parameter(description = "结束时间 (ISO 8601)", required = true) @RequestParam("endTime") String endTime,
            @Parameter(description = "导出格式", required = false) @RequestParam(value = "format", required = false, defaultValue = "csv") String format,
            HttpServletResponse response) throws IOException {
        LocalDateTime start = OffsetDateTime.parse(startTime).withOffsetSameInstant(ZoneOffset.UTC).toLocalDateTime();
        LocalDateTime end = OffsetDateTime.parse(endTime).withOffsetSameInstant(ZoneOffset.UTC).toLocalDateTime();

        String deviceName = deviceBindService.resolveDeviceName(greenhouseId);
        com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<DeviceData> wrapper = new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<>();
        wrapper.eq(DeviceData::getDeviceName, deviceName)
                .between(DeviceData::getReceivedTime, start, end)
                .orderByAsc(DeviceData::getReceivedTime)
                .last("LIMIT 50000");
        List<DeviceData> dataList = deviceDataMapper.selectList(wrapper);

        response.setContentType("text/csv; charset=UTF-8");
        response.setHeader("Content-Disposition", "attachment; filename=sensor_data.csv");
        PrintWriter writer = response.getWriter();
        writer.println("timestamp,greenhouse_id,device_name,temperature,humidity,light,soil_moisture");
        DateTimeFormatter fmt = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
        for (DeviceData item : dataList) {
            if (!StringUtils.hasText(item.getContent())) continue;
            String ts = item.getReceivedTime() != null ? item.getReceivedTime().format(fmt) : "";
            try {
                JSONObject json = JSON.parseObject(item.getContent());
                JSONObject sensors = json.getJSONObject("sensors");
                String temp = sensors != null && sensors.getBigDecimal("temperature") != null ? sensors.getBigDecimal("temperature").toPlainString() : "";
                String hum = sensors != null && sensors.getBigDecimal("humidity") != null ? sensors.getBigDecimal("humidity").toPlainString() : "";
                String light = sensors != null && sensors.getBigDecimal("light") != null ? sensors.getBigDecimal("light").toPlainString() : "";
                String soil = sensors != null && sensors.getBigDecimal("soil_moisture") != null ? sensors.getBigDecimal("soil_moisture").toPlainString() : "";
                writer.println(ts + "," + greenhouseId + "," + deviceName + "," + temp + "," + hum + "," + light + "," + soil);
            } catch (Exception ignore) {
                writer.println(ts + "," + greenhouseId + "," + deviceName + ",,,,");
            }
        }
        writer.flush();
    }
}
