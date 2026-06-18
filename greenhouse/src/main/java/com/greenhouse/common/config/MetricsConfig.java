package com.greenhouse.common.config;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 自定义业务指标注册。
 * 在服务层通过构造注入 MeterRegistry 创建 Counter/Gauge/Timer。
 */
@Configuration
public class MetricsConfig {

    @Bean
    public MeterRegistryCustomizer<MeterRegistry> metricsCommonTags() {
        return registry -> registry.config().commonTags("application", "greenhouse");
    }

    /**
     * 功能接口，避免直接依赖 MeterRegistryCustomizer 的完整类名。
     */
    @FunctionalInterface
    public interface MeterRegistryCustomizer<T> {
        void customize(T registry);
    }

    // --- 预定义的指标构建器 ---

    public static Counter sensorDataCounter(MeterRegistry registry) {
        return Counter.builder("sensor_data_ingested_total")
                .description("Total sensor data records ingested")
                .register(registry);
    }

    public static Counter loginAttemptsCounter(MeterRegistry registry) {
        return Counter.builder("login_attempts_total")
                .description("Total login attempts")
                .register(registry);
    }

    public static Counter alarmChecksCounter(MeterRegistry registry) {
        return Counter.builder("alarm_checks_total")
                .description("Total alarm rule evaluations")
                .register(registry);
    }

    public static Counter alarmTriggeredCounter(MeterRegistry registry) {
        return Counter.builder("alarm_triggered_total")
                .description("Total alarms triggered")
                .register(registry);
    }
}
