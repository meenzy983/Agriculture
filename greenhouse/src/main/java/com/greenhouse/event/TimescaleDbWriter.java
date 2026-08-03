package com.greenhouse.event;

import com.alibaba.fastjson2.JSON;
import com.greenhouse.event.SensorDataEvent;
import com.greenhouse.service.SensorTimescaleService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.event.EventListener;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

import java.time.Duration;

/** 监听 SensorDataEvent → 写入 TimescaleDB，失败则入死信队列 */
@Slf4j
@Component
public class TimescaleDbWriter {

    private final SensorTimescaleService tsService;
    private final RedisTemplate<String, Object> redis;
    private static final String DLQ_KEY = "dlq:tsdb";
    private static final Duration DLQ_TTL = Duration.ofDays(7);

    public TimescaleDbWriter(SensorTimescaleService tsService, RedisTemplate<String, Object> redis) {
        this.tsService = tsService;
        this.redis = redis;
    }

    @Async("mqttExecutor")
    @EventListener
    public void onSensorData(SensorDataEvent event) {
        try {
            // 事件里的 sensorData 已展平，TimescaleDB 需要原始嵌套结构，从 rawPayload 重新解析
            tsService.insertSensorData(event.greenhouseId(), JSON.parseObject(event.rawPayload()));
        } catch (Exception e) {
            log.warn("TimescaleDB 写入失败，入死信队列: {}", e.getMessage());
            try {
                redis.opsForList().leftPush(DLQ_KEY, event.rawPayload());
                redis.expire(DLQ_KEY, DLQ_TTL);
            } catch (Exception ignored) {}
        }
    }
}
