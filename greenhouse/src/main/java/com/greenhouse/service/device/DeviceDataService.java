package com.greenhouse.service.device;

import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONObject;
import com.greenhouse.entity.DeviceData;
import com.greenhouse.mapper.DeviceDataMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;

@Service
public class DeviceDataService {

    @Autowired
    private DeviceDataMapper deviceDataMapper;

    public void processReceivedData(String topic, String payload) {
        // 1. 从 Topic 解析大棚 ID (例如 device/gh_01/data -> gh_01)
        String[] parts = topic.split("/");
        String greenhouseId = parts.length > 1 ? parts[1] : "unknown";

        // 2. 校验 JSON 格式
        try {
            JSON.parseObject(payload);

            // 3. 构造实体并保存到数据库
            DeviceData data = new DeviceData();
            data.setGreenhouseId(greenhouseId);
            data.setContent(payload);
            data.setReceivedTime(LocalDateTime.now());

            deviceDataMapper.insert(data);

            // TODO: 之后这里可以调用 ThresholdCheckService 来判断是否触发告警

        } catch (Exception e) {
            System.err.println("收到非法的JSON数据: " + payload);
        }
    }
}