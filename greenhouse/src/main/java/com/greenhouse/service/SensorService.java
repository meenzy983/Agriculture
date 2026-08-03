package com.greenhouse.service;

import com.greenhouse.dto.response.HistoryDataPoint;

import java.util.List;
import java.util.Map;

public interface SensorService {

    Map<String, Object> getLatestSensorData(String greenhouseId);

    List<HistoryDataPoint> getHistory(String greenhouseId, String startTime,
                                      String endTime, String interval);
}
