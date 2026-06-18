package com.greenhouse.iot.event;

import com.greenhouse.iot.SensorDataEvent;
import com.greenhouse.control.alarm.ThresholdRuleService;
import com.greenhouse.dashboard.SensorWebSocketHandler;
import com.greenhouse.dashboard.CacheService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

/** 监听 SensorDataEvent → WebSocket 推送 + 阈值告警 + Redis 缓存最新数据 */
@Slf4j
@Component
public class AlarmChecker {

    private final ThresholdRuleService thresholdRuleService;
    private final CacheService cacheService;

    public AlarmChecker(ThresholdRuleService thresholdRuleService, CacheService cacheService) {
        this.thresholdRuleService = thresholdRuleService;
        this.cacheService = cacheService;
    }

    @Async("mqttExecutor")
    @EventListener
    public void onSensorData(SensorDataEvent event) {
        SensorWebSocketHandler.pushSensorData(event.greenhouseId(), event.rawPayload());
        thresholdRuleService.checkAndPushAlarm(event.greenhouseId(), event.sensorData());
        // 缓存最新传感器数据到 Redis（TTL 30s）
        cacheService.put(cacheService.sensorKey(event.greenhouseId()),
                         event.sensorData(), cacheService.sensorTtl());
        log.info("📡 设备[{}] → 大棚[{}]", event.deviceName(), event.greenhouseId());
    }
}
