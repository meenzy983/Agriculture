package com.greenhouse.dashboard;

import com.greenhouse.common.result.Result;
import com.greenhouse.dto.request.SensorRequestDto;
import com.greenhouse.dto.response.HistoryDataPoint;
import com.greenhouse.dashboard.SensorService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/sensor")
@Tag(name = "传感器数据", description = "传感器数据查询接口")
public class SensorController {
    private final SensorService sensorService;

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
}
