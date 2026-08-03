package com.greenhouse.controller;

import com.greenhouse.common.result.Result;
import com.greenhouse.dto.request.DeviceBindRequest;
import com.greenhouse.dto.response.DeviceListItemResponse;
import com.greenhouse.service.DeviceBindService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/device")
@Tag(name = "设备管理", description = "IoT设备绑定、列表、解绑接口")
public class DeviceBindController {

    @Autowired
    private DeviceBindService deviceBindService;

    @PostMapping("/bind")
    @Operation(summary = "绑定设备到大棚", description = "录入新设备并绑定到指定大棚")
    public Result<Map<String, String>> bindDevice(
            @Parameter(description = "设备绑定信息", required = true) @Validated @RequestBody DeviceBindRequest request) {
        return deviceBindService.bindDevice(request);
    }

    @GetMapping("/list")
    @Operation(summary = "查询设备列表", description = "按大棚ID查询已绑定的设备列表")
    public Result<List<DeviceListItemResponse>> listDevices(
            @Parameter(description = "大棚ID", required = true) @RequestParam(value = "greenhouseId", required = true) String greenhouseId) {
        return deviceBindService.listDevices(greenhouseId);
    }

    @DeleteMapping("/unbind")
    @Operation(summary = "解绑设备", description = "根据设备ID解除设备与大棚的绑定关系")
    public Result<String> unbindDevice(
            @Parameter(description = "设备ID", required = true) @RequestParam("deviceId") String deviceId) {
        return deviceBindService.unbindDevice(deviceId);
    }
}
