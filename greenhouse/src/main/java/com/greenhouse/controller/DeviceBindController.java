package com.greenhouse.controller;

import com.greenhouse.common.result.Result;
import com.greenhouse.dto.request.DeviceBindRequest;
import com.greenhouse.dto.response.DeviceListItemResponse;
import com.greenhouse.service.greenhouse.DeviceBindService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@CrossOrigin(origins = "*")
@RestController
@RequestMapping("/api/device")
public class DeviceBindController {

    @Autowired
    private DeviceBindService deviceBindService;

    /**
     * 8.1 录入新设备（绑定设备到大棚）
     */
    @PostMapping("/bind")
    public Result<Map<String, String>> bindDevice(@Validated @RequestBody DeviceBindRequest request) {
        return deviceBindService.bindDevice(request);
    }

    /**
     * 8.2 查询设备列表（按大棚）
     */
    @GetMapping("/list")
    public Result<List<DeviceListItemResponse>> listDevices(
            // 这里必须有 @RequestParam，最好显式指定 value，这样最稳妥！
            @RequestParam(value = "greenhouseId", required = true) String greenhouseId) {
        return deviceBindService.listDevices(greenhouseId);}
    /**
     * API 8.4 设备解绑
     * 请求方式: DELETE 或者 POST (推荐 DELETE，更符合 RESTful 规范)
     * 路径: /api/device/unbind?deviceId=你的设备ID
     */
    @DeleteMapping("/unbind")
    public Result<String> unbindDevice(@RequestParam("deviceId") String deviceId) {
        return deviceBindService.unbindDevice(deviceId);
    }
}