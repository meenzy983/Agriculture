package com.greenhouse.service.impl;
import com.greenhouse.service.impl.ThresholdRuleServiceImpl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.greenhouse.dto.request.ThresholdRuleSaveRequest;
import com.greenhouse.service.WebSocketPushService;
import com.greenhouse.entity.LimitRule;
import com.greenhouse.entity.Warning;
import com.greenhouse.mapper.LimitRulesMapper;
import com.greenhouse.mapper.WarningMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Collections;
import java.util.List;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * 阈值告警服务单元测试。使用 Mockito 隔离 MyBatis Mapper 和 WebSocket。
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("阈值告警服务")
class ThresholdRuleServiceTest {

    @Mock private LimitRulesMapper limitRulesMapper;
    @Mock private WarningMapper warningMapper;
    @Mock private WebSocketPushService webSocketPushService;

    @InjectMocks
    private ThresholdRuleServiceImpl service;

    @Nested
    @DisplayName("阈值规则保存")
    class SaveOrUpdateTests {

        @Test @DisplayName("min > max 返回错误")
        void minGreaterThanMaxReturnsError() {
            ThresholdRuleSaveRequest request = new ThresholdRuleSaveRequest();
            request.setGreenhouseId("gh_test");
            request.setIndicator("Temperature");
            request.setMinValue(50.0);
            request.setMaxValue(30.0); // min > max
            request.setEnable(true);

            var result = service.saveOrUpdateThreshold(request);

            assertThat(result.getCode()).isEqualTo(500);
            assertThat(result.getMessage()).contains("最小值不能大于最大值");
            verify(limitRulesMapper, never()).insert(any(LimitRule.class));
        }

        @Test @DisplayName("新建规则 → 调用 insert")
        void newRuleCallsInsert() {
            ThresholdRuleSaveRequest request = new ThresholdRuleSaveRequest();
            request.setGreenhouseId("gh_test");
            request.setIndicator("Humidity");
            request.setMinValue(40.0);
            request.setMaxValue(80.0);
            request.setEnable(true);
            // ruleId 为空 → 新建

            when(limitRulesMapper.insert(any(LimitRule.class))).thenReturn(1);

            var result = service.saveOrUpdateThreshold(request);

            assertThat(result.getCode()).isEqualTo(200);
            verify(limitRulesMapper, times(1)).insert(any(LimitRule.class));
        }

        @Test @DisplayName("有 ruleId → 调用 updateById")
        void existingRuleCallsUpdateById() {
            ThresholdRuleSaveRequest request = new ThresholdRuleSaveRequest();
            request.setRuleId("rule_temp_abc123");
            request.setGreenhouseId("gh_test");
            request.setIndicator("Temperature");
            request.setMinValue(10.0);
            request.setMaxValue(35.0);
            request.setEnable(false);

            when(limitRulesMapper.updateById(any(LimitRule.class))).thenReturn(1);

            var result = service.saveOrUpdateThreshold(request);

            assertThat(result.getCode()).isEqualTo(200);
            verify(limitRulesMapper, times(1)).updateById(any(LimitRule.class));
        }
    }

    @Nested
    @DisplayName("阈值规则删除")
    class DeleteTests {

        @Test @DisplayName("空 ruleId → 抛出异常")
        void emptyRuleIdThrowsException() {
            assertThatThrownBy(() -> service.deleteThresholdRule(null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("ruleId不能为空");

            assertThatThrownBy(() -> service.deleteThresholdRule(""))
                .isInstanceOf(IllegalArgumentException.class);
        }

        @Test @DisplayName("有效 ruleId → 调用 delete")
        void validRuleIdCallsDelete() {
            when(limitRulesMapper.delete(any(LambdaQueryWrapper.class))).thenReturn(1);

            boolean deleted = service.deleteThresholdRule("rule_temp_abc");

            assertThat(deleted).isTrue();
        }
    }

    @Nested
    @DisplayName("阈值规则列表")
    class ListTests {

        @Test @DisplayName("无规则时返回空列表")
        void noRulesReturnsEmptyList() {
            when(limitRulesMapper.selectList(any(LambdaQueryWrapper.class)))
                .thenReturn(Collections.emptyList());

            var result = service.listThresholdRules("gh_empty");

            assertThat(result).isEmpty();
        }
    }

    @Nested
    @DisplayName("告警检查")
    class AlarmCheckTests {

        @Test @DisplayName("超出 max → 推送告警 + 写库")
        void exceedsMaxPushesWarning() {
            LimitRule rule = new LimitRule();
            rule.setRuleId("rule_01");
            rule.setGreenhouseId("gh_01");
            rule.setIndicator("Temperature");
            rule.setMaxValue(35.0);
            rule.setEnable(true);
            java.time.LocalDateTime now = java.time.LocalDateTime.now();
            rule.setUpdateTime(now);

            when(limitRulesMapper.selectList(any(LambdaQueryWrapper.class)))
                .thenReturn(List.of(rule));
            when(warningMapper.insert(any(Warning.class))).thenReturn(1);

            var sensorData = new com.alibaba.fastjson2.JSONObject();
            sensorData.put("Temperature", 40.0);

            service.checkAndPushAlarm("gh_01", sensorData);

            verify(webSocketPushService, times(1)).pushWarning(eq("gh_01"), anyString());
            verify(warningMapper, times(1)).insert(any(Warning.class));
        }

        @Test @DisplayName("低于 min → 推送告警")
        void belowMinPushesWarning() {
            LimitRule rule = new LimitRule();
            rule.setRuleId("rule_02");
            rule.setGreenhouseId("gh_01");
            rule.setIndicator("Humidity");
            rule.setMinValue(30.0);
            rule.setEnable(true);
            rule.setUpdateTime(java.time.LocalDateTime.now());

            when(limitRulesMapper.selectList(any(LambdaQueryWrapper.class)))
                .thenReturn(List.of(rule));
            when(warningMapper.insert(any(Warning.class))).thenReturn(1);

            var sensorData = new com.alibaba.fastjson2.JSONObject();
            sensorData.put("Humidity", 15.0);

            service.checkAndPushAlarm("gh_01", sensorData);

            verify(webSocketPushService, times(1)).pushWarning(eq("gh_01"), anyString());
        }

        @Test @DisplayName("正常值 → 不告警")
        void valueInRangeNoWarning() {
            LimitRule rule = new LimitRule();
            rule.setRuleId("rule_03");
            rule.setGreenhouseId("gh_01");
            rule.setIndicator("Temperature");
            rule.setMinValue(10.0);
            rule.setMaxValue(35.0);
            rule.setEnable(true);
            rule.setUpdateTime(java.time.LocalDateTime.now());

            when(limitRulesMapper.selectList(any(LambdaQueryWrapper.class)))
                .thenReturn(List.of(rule));

            var sensorData = new com.alibaba.fastjson2.JSONObject();
            sensorData.put("Temperature", 25.0);

            service.checkAndPushAlarm("gh_01", sensorData);

            verify(webSocketPushService, never()).pushWarning(anyString(), anyString());
            verify(warningMapper, never()).insert(any(Warning.class));
        }

        @Test @DisplayName("规则禁用 → 不告警")
        void disabledRuleNoWarning() {
            LimitRule rule = new LimitRule();
            rule.setRuleId("rule_04");
            rule.setGreenhouseId("gh_01");
            rule.setIndicator("Temperature");
            rule.setMaxValue(35.0);
            rule.setEnable(false); // 已禁用
            rule.setUpdateTime(java.time.LocalDateTime.now());

            when(limitRulesMapper.selectList(any(LambdaQueryWrapper.class)))
                .thenReturn(List.of(rule));

            var sensorData = new com.alibaba.fastjson2.JSONObject();
            sensorData.put("Temperature", 40.0);

            service.checkAndPushAlarm("gh_01", sensorData);

            verify(webSocketPushService, never()).pushWarning(anyString(), anyString());
            verify(warningMapper, never()).insert(any(Warning.class));
        }

        @Test @DisplayName("缺失传感器指标 → 不告警")
        void missingIndicatorNoWarning() {
            LimitRule rule = new LimitRule();
            rule.setRuleId("rule_05");
            rule.setGreenhouseId("gh_01");
            rule.setIndicator("Luminance"); // 传感器数据无此字段
            rule.setMaxValue(1000.0);
            rule.setEnable(true);
            rule.setUpdateTime(java.time.LocalDateTime.now());

            when(limitRulesMapper.selectList(any(LambdaQueryWrapper.class)))
                .thenReturn(List.of(rule));

            var sensorData = new com.alibaba.fastjson2.JSONObject();
            sensorData.put("Temperature", 40.0);

            service.checkAndPushAlarm("gh_01", sensorData);

            verify(webSocketPushService, never()).pushWarning(anyString(), anyString());
        }
    }
}
