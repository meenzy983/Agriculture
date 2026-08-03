package com.greenhouse.service.impl;
import com.greenhouse.service.DeviceBindService;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.greenhouse.common.result.Result;
import com.greenhouse.dto.request.DeviceBindRequest;
import com.greenhouse.dto.response.DeviceListItemResponse;
import com.greenhouse.entity.DeviceBind;
import com.greenhouse.entity.DeviceData;
import com.greenhouse.mapper.DeviceBindMapper;
import com.greenhouse.mapper.DeviceDataMapper;
import com.greenhouse.util.DeviceTopicUtil;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
@Slf4j
public class DeviceBindServiceImpl implements DeviceBindService {

    @Autowired
    private DeviceBindMapper deviceBindMapper;

    @Autowired
    private DeviceDataMapper deviceDataMapper;

    // --- 8.1 录入新设备 ---
    @Override
    public Result<Map<String, String>> bindDevice(DeviceBindRequest request) {
        // 校验设备ID是否已存在
        DeviceBind existDevice = deviceBindMapper.selectById(request.getDeviceId());
        if (existDevice != null) {
            return Result.error(409, "设备ID已存在");
        }

        // 保存设备绑定信息
        DeviceBind newDevice = new DeviceBind();
        newDevice.setDeviceId(request.getDeviceId());
        newDevice.setGreenhouseId(request.getGreenhouseId());
        newDevice.setDeviceType(request.getDeviceType());
        newDevice.setName(request.getName());
        newDevice.setCreateTime(LocalDateTime.now());

        deviceBindMapper.insert(newDevice);

        // 构造成功返回的数据格式
        Map<String, String> data = new HashMap<>();
        data.put("deviceId", request.getDeviceId());
        data.put("greenhouseId", request.getGreenhouseId());

        return Result.success("设备绑定成功", data);
    }


    // 在 DeviceBindService 类中添加
    @Override
    public String resolveDeviceName(String greenhouseId) {
        if (greenhouseId == null || greenhouseId.trim().isEmpty()) {
            throw new IllegalArgumentException("error: 无效的大棚ID");
        }
        // 查询该大棚绑定的第一个设备（可根据业务调整规则，比如按创建时间取第一个）
        QueryWrapper<DeviceBind> wrapper = new QueryWrapper<>();
        wrapper.eq("greenhouse_id", greenhouseId)
                .last("LIMIT 1");
        DeviceBind bind = deviceBindMapper.selectOne(wrapper);
        if (bind == null || bind.getDeviceId() == null || bind.getDeviceId().trim().isEmpty()) {
            throw new IllegalArgumentException("error: 大棚未绑定设备");
        }
        // 可选：使用 DeviceTopicUtil 规范化设备名
        return DeviceTopicUtil.normalizeDeviceName(bind.getDeviceId());
    }
    // --- 8.2 查询设备列表 ---
    @Override
    public Result<List<DeviceListItemResponse>> listDevices(String greenhouseId) {
        // 1. 查询该大棚下绑定的所有设备
        QueryWrapper<DeviceBind> queryWrapper = new QueryWrapper<>();
        queryWrapper.eq("greenhouse_id", greenhouseId);
        List<DeviceBind> bindList = deviceBindMapper.selectList(queryWrapper);

        // 2. 查询该大棚最新的一条温湿度上报数据，用来判断设备是否在线
        QueryWrapper<DeviceData> dataQuery = new QueryWrapper<>();
        dataQuery.eq("greenhouse_id", greenhouseId)
                .orderByDesc("received_time")
                .last("LIMIT 1");
        DeviceData latestData = deviceDataMapper.selectOne(dataQuery);

        // 判断逻辑：如果最后上报时间在 5 分钟内，则认为在线
        boolean isOnline = false;
        String lastSeenStr = null;
        if (latestData != null && latestData.getReceivedTime() != null) {
            LocalDateTime lastTime = latestData.getReceivedTime();
            // 转换为 ISO 8601 字符串
            ZonedDateTime zdt = lastTime.atZone(ZoneId.systemDefault());
            lastSeenStr = zdt.format(DateTimeFormatter.ISO_OFFSET_DATE_TIME);

            if (Duration.between(lastTime, LocalDateTime.now()).toMinutes() <= 5) {
                isOnline = true;
            }
        }

        // 3. 拼装返回数据
        List<DeviceListItemResponse> responseList = new ArrayList<>();
        for (DeviceBind bind : bindList) {
            DeviceListItemResponse item = new DeviceListItemResponse();
            item.setDeviceId(bind.getDeviceId());
            item.setName(bind.getName());
            item.setDeviceType(bind.getDeviceType());
            item.setStatus(isOnline ? "online" : "offline");
            item.setLastSeen(lastSeenStr);
            responseList.add(item);
        }

        return Result.success("success", responseList);
    }
    // --- 8.3 根据设备ID反查所属大棚ID ---
    /**
     * 给外部接口调用（如 Controller），返回统一的结果对象
     */
    @Override
    public Result<String> getGreenhouseIdByDeviceId(String deviceId) {
        String greenhouseId = queryGreenhouseId(deviceId);
        if (greenhouseId == null) {
            return Result.error(404, "未找到该设备所属的大棚绑定信息");
        }
        return Result.success("查询成功", greenhouseId);
    }

    /**
     * 给内部 Service 调用，直接返回字符串或抛出异常
     */
    @Override
    public String queryGreenhouseId(String deviceId) {
        if (deviceId == null || deviceId.trim().isEmpty()) {
            return null;
        }

        // 由于 device_id 是主键，直接 selectById 效率最高
        DeviceBind bind = deviceBindMapper.selectById(deviceId);

        if (bind != null && bind.getGreenhouseId() != null) {
            return bind.getGreenhouseId();
        }
        return null;
    }
    // --- 8.4 解绑设备 ---
    @Override
    public Result<String> unbindDevice(String deviceId) {
        // 1. 基础校验
        if (deviceId == null || deviceId.trim().isEmpty()) {
            return Result.error(400, "设备ID不能为空");
        }

        // 2. 查询设备是否存在（顺便查出它属于哪个大棚，方便打日志）
        DeviceBind existDevice = deviceBindMapper.selectById(deviceId);
        if (existDevice == null) {
            return Result.error(404, "解绑失败：设备不存在或已经解绑");
        }

        // 3. 执行物理删除（从绑定表中移除）
        int rows = deviceBindMapper.deleteById(deviceId);

        if (rows > 0) {
            log.info("设备 [{}] 已从大棚 [{}] 成功解绑", deviceId, existDevice.getGreenhouseId());
            return Result.success("设备解绑成功", null);
        } else {
            return Result.error(500, "解绑失败：数据库异常，请稍后重试");
        }
    }
}
