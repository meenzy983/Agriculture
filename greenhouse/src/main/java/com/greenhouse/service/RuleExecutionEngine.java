package com.greenhouse.service;

import com.alibaba.fastjson2.JSONObject;

public interface RuleExecutionEngine {

    void evaluateAndExecute(String greenhouseId, JSONObject sensorData);
}
