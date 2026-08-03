package com.greenhouse.service;

import com.alibaba.fastjson2.JSONObject;
import com.greenhouse.dto.response.HistoryDataPoint;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

public interface SensorTimescaleService {

    void insertSensorData(String greenhouseId, JSONObject payload);

    Map<String, Object> getLatest(String greenhouseId);

    List<HistoryDataPoint> getHistory(String greenhouseId, LocalDateTime start,
                                      LocalDateTime end, String interval);
}
