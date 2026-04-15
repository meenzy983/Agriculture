package com.greenhouse.controller;

import com.greenhouse.common.result.Result;
import com.greenhouse.dto.response.DeviceControlResponse;
import com.greenhouse.service.device.DeviceControlService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/device")
public class DeviceControlController {

    @Autowired
    private DeviceControlService deviceControlService;

    /**
     * 设备控制接口
     * 示例: GET /api/device/command?greenhouseId=gh_01&device=Motor&turnOn=true
     */
    @GetMapping("/command")
    public Result<DeviceControlResponse> controlDevice(
            @RequestParam String greenhouseId,
            @RequestParam String device,
            @RequestParam Boolean turnOn) {

        return deviceControlService.sendCommand(greenhouseId, device, turnOn);
    }
}