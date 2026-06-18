package com.greenhouse.iot.event;

import com.greenhouse.iot.SensorDataEvent;
import com.greenhouse.control.strategy.RuleExecutionEngine;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

/** 监听 SensorDataEvent → 触发联动规则引擎 */
@Slf4j
@Component
public class RuleEngineTrigger {

    private final RuleExecutionEngine ruleExecutionEngine;

    public RuleEngineTrigger(RuleExecutionEngine ruleExecutionEngine) {
        this.ruleExecutionEngine = ruleExecutionEngine;
    }

    @Async("mqttExecutor")
    @EventListener
    public void onSensorData(SensorDataEvent event) {
        ruleExecutionEngine.evaluateAndExecute(event.greenhouseId(), event.sensorData());
    }
}
