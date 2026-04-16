package com.greenhouse.controller;

import com.greenhouse.common.result.Result;
import com.greenhouse.dto.request.SensorRequestDto;
import com.greenhouse.dto.response.HistoryDataPoint;
import com.greenhouse.service.SensorService;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/sensor")
public class SensorController {
    private final SensorService sensorService;

    public SensorController(SensorService sensorService) {
        this.sensorService = sensorService;
    }

    @PostMapping("/request")
    public Result<Map<String, Object>> requestLatest(@RequestBody SensorRequestDto request) {
        try {
            if (request == null || !StringUtils.hasText(request.getGreenhouseId())) {
                // 错误时只返回 code 和 message，不携带 data
                return Result.error(400, "error: 无效的大棚ID");
            }
            if (!"request_data".equals(request.getAction())) {
                return Result.error(400, "error: action 必须为 request_data");
            }
            Map<String, Object> data = sensorService.getLatestSensorData(request.getGreenhouseId());
            // success 需要两个参数：消息和数据
            return Result.success("success", data);
        } catch (Exception e) {
            return Result.error(500, e.getMessage());
        }
    }

    @GetMapping("/history")
    public Result<List<HistoryDataPoint>> history(@RequestParam("greenhouseId") String greenhouseId,
                                                  @RequestParam("startTime") String startTime,
                                                  @RequestParam("endTime") String endTime,
                                                  @RequestParam(value = "interval", required = false, defaultValue = "hour") String interval) {
        try {
            List<HistoryDataPoint> data = sensorService.getHistory(greenhouseId, startTime, endTime, interval);
            return Result.success("success", data);
        } catch (Exception e) {
            return Result.error(500, e.getMessage());
        }
    }
}