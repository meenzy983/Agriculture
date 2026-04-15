package com.greenhouse.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.greenhouse.entity.Greenhouse;
import com.greenhouse.mapper.GreenhouseMapper;
import com.greenhouse.util.DeviceTopicUtil;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

@Service
public class DeviceBindingService {
    private final GreenhouseMapper greenhouseMapper;

    public DeviceBindingService(GreenhouseMapper greenhouseMapper) {
        this.greenhouseMapper = greenhouseMapper;
    }

    public String resolveDeviceName(String greenhouseId) {
        if (!StringUtils.hasText(greenhouseId)) {
            throw new IllegalArgumentException("error: 无效的大棚ID");
        }
        LambdaQueryWrapper<Greenhouse> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(Greenhouse::getGreenhouseId, greenhouseId).last("LIMIT 1");
        Greenhouse bind = greenhouseMapper.selectOne(wrapper);
        if (bind == null || !StringUtils.hasText(bind.getDeviceId())) {
            throw new IllegalArgumentException("error: 大棚未绑定设备");
        }
        return DeviceTopicUtil.normalizeDeviceName(bind.getDeviceId());
    }
}
