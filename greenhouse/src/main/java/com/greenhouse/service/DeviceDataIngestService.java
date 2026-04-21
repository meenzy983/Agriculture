package com.greenhouse.service;

import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONObject;
import com.greenhouse.entity.DeviceData;
import com.greenhouse.mapper.DeviceDataMapper;
import com.greenhouse.service.strategy.RuleExecutionEngine;
// 💡 导入咱们写好的设备绑定服务 (请根据你的实际包路径确认是否一致)
import com.greenhouse.service.greenhouse.DeviceBindService;
import com.greenhouse.util.DeviceTopicUtil;
import java.time.LocalDateTime;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import com.greenhouse.service.alarm.ThresholdRuleService;
import com.greenhouse.util.DeviceTopicUtil;
import java.time.LocalDateTime;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

@Slf4j
@Service
public class DeviceDataIngestService {

    private final DeviceDataMapper deviceDataMapper;
    private final RuleExecutionEngine ruleExecutionEngine;
    // 💡 核心改动 1：引入 DeviceBindService
    private final DeviceBindService deviceBindService;
    // 💡 核心改动 1：加入阈值告警引擎
    private final ThresholdRuleService thresholdRuleService;

    // 构造函数注入
    public DeviceDataIngestService(DeviceDataMapper deviceDataMapper,
                                   RuleExecutionEngine ruleExecutionEngine,
                                   DeviceBindService deviceBindService,
                                   ThresholdRuleService thresholdRuleService) {
        this.deviceDataMapper = deviceDataMapper;
        this.ruleExecutionEngine = ruleExecutionEngine;
        this.deviceBindService = deviceBindService;
        this.thresholdRuleService = thresholdRuleService;
    }

    public void ingest(String topic, String payload) {
        String deviceName = DeviceTopicUtil.extractDeviceNameFromDataTopic(topic);
        if (!StringUtils.hasText(deviceName) || !StringUtils.hasText(payload)) {
            return;
        }
        // 💡 核心改动 2：动态反查大棚 ID (顺藤摸瓜)
        // 直接调用你写好的 queryGreenhouseId 方法
        String greenhouseId = deviceBindService.queryGreenhouseId(deviceName);
        // 1. 数据常规落库
        DeviceData deviceData = new DeviceData();
        deviceData.setGreenhouseId(greenhouseId);
        deviceData.setDeviceName(deviceName);
        deviceData.setContent(payload);
        deviceData.setReceivedTime(LocalDateTime.now());
        deviceDataMapper.insert(deviceData);



        // 💡 核心改动 3：增加安全拦截
        if (!StringUtils.hasText(greenhouseId)) {
            log.warn("⚠️ 收到设备 [{}] 的数据，但在数据库中未找到其绑定的大棚，跳过联动规则检查。", deviceName);
            return; // 找不到主人的野设备，直接不管它，防止程序往下走报错
        }

        // 4. 唤醒引擎进行裁决
        try {
            // 将接收到的字符串数据转成 JSON 对象
            JSONObject sensorData = JSON.parseObject(payload);

            log.info("📡 接收到设备 [{}] 的数据，该设备属于大棚 [{}]，准备唤醒规则引擎...", deviceName, greenhouseId);

            // 💡 核心改动 2：兵分两路，互不干扰

            // 第 1 路：触发纯数值告警检查 (查 limit_rules，推 WebSocket 给大屏)
            thresholdRuleService.checkAndPushAlarm(greenhouseId, sensorData);

            // 第 2 路：触发硬件联动控制引擎 (查 link_rules，下发 MQTT 控电机)
            ruleExecutionEngine.evaluateAndExecute(greenhouseId, sensorData);

        } catch (Exception e) {
            log.error("❌ 唤醒规则引擎失败，请检查 JSON 格式或引擎逻辑: {}", e.getMessage());
        }
    }
}