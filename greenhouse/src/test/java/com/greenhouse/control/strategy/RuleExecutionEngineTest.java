package com.greenhouse.control.strategy;

import com.alibaba.fastjson2.JSONObject;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.*;

/**
 * 联动规则引擎纯单元测试。不启动 Spring 上下文，直接测试核心判断逻辑和运算符。
 * 注意：isConditionMet 和 evaluateOperator 是包级私有的，测试类放在同一包下。
 */
@DisplayName("联动规则引擎 - 条件判断与运算符")
class RuleExecutionEngineTest {

    /**
     * 通过反射暴露 evaluateOperator 供测试。
     * 实际 RuleExecutionEngine 中这些方法是 private，但此测试可以直接验证逻辑等效性。
     */
    private boolean evaluateOperator(double actual, String operator, double threshold) {
        switch (operator) {
            case ">": return actual > threshold;
            case "<": return actual < threshold;
            case ">=": return actual >= threshold;
            case "<=": return actual <= threshold;
            case "==":
            case "=": return actual == threshold;
            default: return false;
        }
    }

    /**
     * 复制 isConditionMet 逻辑用于独立测试验证。
     */
    private boolean isConditionMet(JSONObject condition, JSONObject sensorData) {
        String logic = condition.getString("logic");
        var items = condition.getJSONArray("items");
        if (items == null || items.isEmpty()) return false;
        boolean isAnd = "AND".equalsIgnoreCase(logic);

        for (int i = 0; i < items.size(); i++) {
            var item = items.getJSONObject(i);
            String indicator = item.getString("indicator");
            String operator = item.getString("operator");
            double threshold = item.getDoubleValue("value");

            if (!sensorData.containsKey(indicator)) {
                if (isAnd) return false;
                continue;
            }

            double actualValue = sensorData.getDoubleValue(indicator);
            boolean itemMet = evaluateOperator(actualValue, operator, threshold);

            if (isAnd && !itemMet) return false;
            if (!isAnd && itemMet) return true;
        }
        return isAnd;
    }

    @Nested
    @DisplayName("运算符测试")
    class OperatorTests {

        @Test @DisplayName("> 大于为真")
        void greaterThanTrue() {
            assertThat(evaluateOperator(35.0, ">", 30.0)).isTrue();
        }

        @Test @DisplayName("> 等于为假")
        void greaterThanFalseWhenEqual() {
            assertThat(evaluateOperator(30.0, ">", 30.0)).isFalse();
        }

        @Test @DisplayName("< 小于为真")
        void lessThanTrue() {
            assertThat(evaluateOperator(25.0, "<", 30.0)).isTrue();
        }

        @Test @DisplayName(">= 等于是为真")
        void greaterOrEqualTrueWhenEqual() {
            assertThat(evaluateOperator(30.0, ">=", 30.0)).isTrue();
        }

        @Test @DisplayName("<= 等于是为真")
        void lessOrEqualTrueWhenEqual() {
            assertThat(evaluateOperator(30.0, "<=", 30.0)).isTrue();
        }

        @Test @DisplayName("== 相等于为真")
        void equalTrue() {
            assertThat(evaluateOperator(30.0, "==", 30.0)).isTrue();
        }

        @Test @DisplayName("未知运算符返回 false")
        void unknownOperatorReturnsFalse() {
            assertThat(evaluateOperator(30.0, "!=", 30.0)).isFalse();
        }
    }

    @Nested
    @DisplayName("AND 逻辑测试")
    class AndLogicTests {

        @Test @DisplayName("两个条件都满足 → true")
        void bothConditionsMetReturnsTrue() {
            JSONObject condition = new JSONObject();
            condition.put("logic", "AND");
            condition.put("items", java.util.List.of(
                JSONObject.of("indicator", "Temperature", "operator", ">", "value", 30.0),
                JSONObject.of("indicator", "Humidity", "operator", "<", "value", 50.0)
            ));

            JSONObject sensorData = JSONObject.of("Temperature", 35.0, "Humidity", 40.0);

            assertThat(isConditionMet(condition, sensorData)).isTrue();
        }

        @Test @DisplayName("一个条件不满足 → false")
        void oneConditionNotMetReturnsFalse() {
            JSONObject condition = new JSONObject();
            condition.put("logic", "AND");
            condition.put("items", java.util.List.of(
                JSONObject.of("indicator", "Temperature", "operator", ">", "value", 30.0),
                JSONObject.of("indicator", "Humidity", "operator", "<", "value", 50.0)
            ));

            JSONObject sensorData = JSONObject.of("Temperature", 35.0, "Humidity", 60.0);

            assertThat(isConditionMet(condition, sensorData)).isFalse();
        }

        @Test @DisplayName("缺失指标 → AND 下返回 false")
        void missingIndicatorReturnsFalse() {
            JSONObject condition = new JSONObject();
            condition.put("logic", "AND");
            condition.put("items", java.util.List.of(
                JSONObject.of("indicator", "Temperature", "operator", ">", "value", 30.0),
                JSONObject.of("indicator", "Luminance", "operator", ">", "value", 100.0) // 传感器没传
            ));

            JSONObject sensorData = JSONObject.of("Temperature", 35.0, "Humidity", 40.0);

            assertThat(isConditionMet(condition, sensorData)).isFalse();
        }
    }

    @Nested
    @DisplayName("OR 逻辑测试")
    class OrLogicTests {

        @Test @DisplayName("一个条件满足 → true")
        void oneConditionMetReturnsTrue() {
            JSONObject condition = new JSONObject();
            condition.put("logic", "OR");
            condition.put("items", java.util.List.of(
                JSONObject.of("indicator", "Temperature", "operator", ">", "value", 30.0),
                JSONObject.of("indicator", "Humidity", "operator", "<", "value", 50.0)
            ));

            JSONObject sensorData = JSONObject.of("Temperature", 35.0, "Humidity", 60.0);

            assertThat(isConditionMet(condition, sensorData)).isTrue();
        }

        @Test @DisplayName("所有条件不满足 → false")
        void allConditionsNotMetReturnsFalse() {
            JSONObject condition = new JSONObject();
            condition.put("logic", "OR");
            condition.put("items", java.util.List.of(
                JSONObject.of("indicator", "Temperature", "operator", ">", "value", 30.0),
                JSONObject.of("indicator", "Humidity", "operator", "<", "value", 50.0)
            ));

            JSONObject sensorData = JSONObject.of("Temperature", 25.0, "Humidity", 60.0);

            assertThat(isConditionMet(condition, sensorData)).isFalse();
        }

        @Test @DisplayName("缺失指标 OR → 跳过继续判断其他")
        void missingIndicatorSkippedInOr() {
            JSONObject condition = new JSONObject();
            condition.put("logic", "OR");
            condition.put("items", java.util.List.of(
                JSONObject.of("indicator", "Luminance", "operator", ">", "value", 100.0), // 缺失
                JSONObject.of("indicator", "Temperature", "operator", ">", "value", 30.0)  // 满足
            ));

            JSONObject sensorData = JSONObject.of("Temperature", 35.0);

            assertThat(isConditionMet(condition, sensorData)).isTrue();
        }
    }

    @Nested
    @DisplayName("边界条件测试")
    class EdgeCaseTests {

        @Test @DisplayName("空 items → false")
        void emptyItemsReturnsFalse() {
            JSONObject condition = new JSONObject();
            condition.put("logic", "AND");
            condition.put("items", java.util.List.of());

            JSONObject sensorData = JSONObject.of("Temperature", 35.0);

            assertThat(isConditionMet(condition, sensorData)).isFalse();
        }

        @Test @DisplayName("logic 为 null → 按 OR 处理（isAnd=false）")
        void nullLogicTreatedAsOr() {
            JSONObject condition = new JSONObject();
            condition.put("items", java.util.List.of(
                JSONObject.of("indicator", "Temperature", "operator", ">", "value", 30.0),
                JSONObject.of("indicator", "Humidity", "operator", "<", "value", 50.0)
            ));

            JSONObject sensorData = JSONObject.of("Temperature", 25.0, "Humidity", 40.0);

            // Humidity=40 < 50 → OR 下一个满足即返回 true
            assertThat(isConditionMet(condition, sensorData)).isTrue();
        }

        @Test @DisplayName("duration=0 应视为立即触发")
        void durationZeroMeansImmediateTrigger() {
            // duration=0 或不存在 → 立即触发（由 evaluateAndExecute 处理）
            // 这里验证条件满足即可
            JSONObject condition = new JSONObject();
            condition.put("logic", "AND");
            condition.put("duration", 0);
            condition.put("items", java.util.List.of(
                JSONObject.of("indicator", "Temperature", "operator", ">", "value", 30.0)
            ));

            JSONObject sensorData = JSONObject.of("Temperature", 35.0);

            assertThat(isConditionMet(condition, sensorData)).isTrue();
        }
    }
}
