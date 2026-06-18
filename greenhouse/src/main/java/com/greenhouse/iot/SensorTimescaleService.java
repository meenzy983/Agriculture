package com.greenhouse.iot;

import com.alibaba.fastjson2.JSONObject;
import com.greenhouse.dto.response.HistoryDataPoint;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;

import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * TimescaleDB 传感器时序数据服务。
 * 负责传感器数据的写入和历史查询。
 */
@Slf4j
@Service
public class SensorTimescaleService {

    private final JdbcTemplate jdbc;
    private final NamedParameterJdbcTemplate namedJdbc;

    public SensorTimescaleService(@Qualifier("tsdbJdbcTemplate") JdbcTemplate tsdbJdbcTemplate,
                                   @Qualifier("tsdbNamedJdbcTemplate") NamedParameterJdbcTemplate tsdbNamedJdbcTemplate) {
        this.jdbc = tsdbJdbcTemplate;
        this.namedJdbc = tsdbNamedJdbcTemplate;
    }

    /**
     * 写入一条传感器数据到 TimescaleDB 超表。
     */
    public void insertSensorData(String greenhouseId, JSONObject payload) {
        try {
            JSONObject sensors = payload.getJSONObject("sensors");
            JSONObject actuators = payload.getJSONObject("actuators");
            String deviceId = payload.getString("device_id");
            long ts = payload.getLongValue("timestamp");
            Instant time = ts > 0 ? Instant.ofEpochMilli(ts) : Instant.now();

            jdbc.update(
                "INSERT INTO sensor_data (time, greenhouse_id, device_id, " +
                "temperature, humidity, light, soil_moisture, " +
                "light_status, fan_status, pump_status, curtain_status) " +
                "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                Timestamp.from(time),
                greenhouseId,
                deviceId,
                sensors != null ? sensors.getDouble("temperature") : null,
                sensors != null ? sensors.getDouble("humidity") : null,
                sensors != null ? sensors.getDouble("light") : null,
                sensors != null ? sensors.getDouble("soil_moisture") : null,
                actuators != null ? actuators.getBoolean("light") : null,
                actuators != null ? actuators.getBoolean("fan") : null,
                actuators != null ? actuators.getBoolean("pump") : null,
                actuators != null ? actuators.getBoolean("curtain") : null
            );
        } catch (Exception e) {
            log.error("写入 TimescaleDB 失败 (非致命): {}", e.getMessage());
        }
    }

    /**
     * 获取指定大棚最新一条传感器数据。
     */
    public Map<String, Object> getLatest(String greenhouseId) {
        try {
            return jdbc.queryForMap(
                "SELECT * FROM sensor_data " +
                "WHERE greenhouse_id = ? " +
                "ORDER BY time DESC LIMIT 1",
                greenhouseId
            );
        } catch (Exception e) {
            return null;
        }
    }

    /**
     * 查询历史传感器数据（按时间聚合）。
     */
    public List<HistoryDataPoint> getHistory(String greenhouseId,
                                              LocalDateTime start, LocalDateTime end,
                                              String interval) {
        String bucketInterval;
        switch (interval != null ? interval.toLowerCase() : "hour") {
            case "5m":  bucketInterval = "5 minutes"; break;
            case "30m": bucketInterval = "30 minutes"; break;
            case "hour": bucketInterval = "1 hour"; break;
            case "day":  bucketInterval = "1 day"; break;
            case "week": bucketInterval = "1 week"; break;
            default:     bucketInterval = "1 hour"; break;
        }

        String sql = "SELECT " +
            "time_bucket(INTERVAL '" + bucketInterval + "', time) AS bucket, " +
            "AVG(temperature) AS avg_temperature, " +
            "AVG(humidity) AS avg_humidity, " +
            "AVG(light) AS avg_light, " +
            "AVG(soil_moisture) AS avg_soil_moisture " +
            "FROM sensor_data " +
            "WHERE greenhouse_id = :greenhouseId " +
            "AND time >= :startTime AND time <= :endTime " +
            "GROUP BY bucket " +
            "ORDER BY bucket ASC";

        MapSqlParameterSource params = new MapSqlParameterSource();
        params.addValue("greenhouseId", greenhouseId);
        params.addValue("startTime", Timestamp.valueOf(start));
        params.addValue("endTime", Timestamp.valueOf(end));

        List<Map<String, Object>> rows = namedJdbc.queryForList(sql, params);
        List<HistoryDataPoint> result = new ArrayList<>();
        DateTimeFormatter fmt = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

        for (Map<String, Object> row : rows) {
            HistoryDataPoint point = new HistoryDataPoint();
            Object bucket = row.get("bucket");
            if (bucket instanceof Timestamp ts) {
                point.setTime(ts.toLocalDateTime().format(fmt));
            }
            point.setTemperature(toDouble(row.get("avg_temperature")));
            point.setHumidity(toDouble(row.get("avg_humidity")));
            point.setLight(toDouble(row.get("avg_light")));
            point.setSoilMoisture(toDouble(row.get("avg_soil_moisture")));
            result.add(point);
        }
        return result;
    }

    private Double toDouble(Object val) {
        if (val instanceof Number n) return n.doubleValue();
        return null;
    }
}
