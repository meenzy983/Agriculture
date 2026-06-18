package com.greenhouse.iot.event;

import com.alibaba.fastjson2.JSONObject;
import com.greenhouse.control.alarm.ThresholdRuleService;
import com.greenhouse.entity.LimitRule;
import com.greenhouse.entity.Warning;
import com.greenhouse.mapper.LimitRulesMapper;
import com.greenhouse.mapper.WarningMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.*;

/**
 * 告警检查集成测试。使用 H2 内存数据库完整验证阈值告警流程。
 * 不 Mock — 走真实 MyBatis + H2 路径。
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
@ActiveProfiles("test")
@DisplayName("告警检查集成测试")
class AlarmCheckIntegrationTest {

    @Autowired private ThresholdRuleService alarmService;
    @Autowired private LimitRulesMapper limitRulesMapper;
    @Autowired private WarningMapper warningMapper;

    @Nested
    @DisplayName("数据驱动告警场景")
    class AlarmScenarios {

        @BeforeEach
        void cleanWarnings() {
            // 清理之前的告警记录
            var allWarnings = warningMapper.selectList(null);
            if (allWarnings != null) {
                allWarnings.forEach(w -> warningMapper.deleteById(w.getId()));
            }
            // 清理之前的规则
            var allRules = limitRulesMapper.selectList(null);
            if (allRules != null) {
                allRules.forEach(r -> limitRulesMapper.deleteById(r.getRuleId()));
            }
        }

        @Test @DisplayName("温度超标 → 写入告警记录")
        void temperatureExceedsMaxCreatesWarning() {
            // Given: 插入一条阈值规则 (Temperature, max=30)
            LimitRule rule = new LimitRule();
            rule.setRuleId("integration_rule_01");
            rule.setGreenhouseId("gh_01");
            rule.setIndicator("Temperature");
            rule.setMaxValue(30.0);
            rule.setEnable(true);
            rule.setUpdateTime(LocalDateTime.now());
            limitRulesMapper.insert(rule);

            // When: 传感器数据温度超标
            JSONObject sensorData = new JSONObject();
            sensorData.put("Temperature", 38.5);
            alarmService.checkAndPushAlarm("gh_01", sensorData);

            // Then: 告警记录应被写入
            var warnings = warningMapper.selectList(null);
            assertThat(warnings)
                .isNotEmpty()
                .anyMatch(w -> w.getContent().contains("Temperature"));
        }

        @Test @DisplayName("正常温度 → 不创建告警")
        void normalTemperatureCreatesNoWarning() {
            LimitRule rule = new LimitRule();
            rule.setRuleId("integration_rule_02");
            rule.setGreenhouseId("gh_01");
            rule.setIndicator("Temperature");
            rule.setMinValue(10.0);
            rule.setMaxValue(35.0);
            rule.setEnable(true);
            rule.setUpdateTime(LocalDateTime.now());
            limitRulesMapper.insert(rule);

            JSONObject sensorData = new JSONObject();
            sensorData.put("Temperature", 25.0);
            alarmService.checkAndPushAlarm("gh_01", sensorData);

            var warnings = warningMapper.selectList(null);
            assertThat(warnings)
                .noneMatch(w -> w.getContent() != null && w.getContent().contains("Temperature"));
        }

        @Test @DisplayName("禁用规则 → 不触发告警")
        void disabledRuleCreatesNoWarning() {
            LimitRule rule = new LimitRule();
            rule.setRuleId("integration_rule_03");
            rule.setGreenhouseId("gh_01");
            rule.setIndicator("Humidity");
            rule.setMaxValue(80.0);
            rule.setEnable(false); // 禁用
            rule.setUpdateTime(LocalDateTime.now());
            limitRulesMapper.insert(rule);

            JSONObject sensorData = new JSONObject();
            sensorData.put("Humidity", 95.0);
            alarmService.checkAndPushAlarm("gh_01", sensorData);

            var warnings = warningMapper.selectList(null);
            assertThat(warnings).isEmpty();
        }

        @Test @DisplayName("低于下限 → 触发告警")
        void belowMinTriggersWarning() {
            LimitRule rule = new LimitRule();
            rule.setRuleId("integration_rule_04");
            rule.setGreenhouseId("gh_01");
            rule.setIndicator("Humidity");
            rule.setMinValue(40.0);
            rule.setEnable(true);
            rule.setUpdateTime(LocalDateTime.now());
            limitRulesMapper.insert(rule);

            JSONObject sensorData = new JSONObject();
            sensorData.put("Humidity", 25.0);
            alarmService.checkAndPushAlarm("gh_01", sensorData);

            var warnings = warningMapper.selectList(null);
            assertThat(warnings)
                .isNotEmpty()
                .anyMatch(w -> w.getContent().contains("低于下限"));
        }
    }
}
