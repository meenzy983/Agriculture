package com.greenhouse.controller;

import com.greenhouse.common.result.Result;
import com.greenhouse.service.DeviceCommandService;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/device")
public class DeviceControlController {
    private final DeviceCommandService deviceCommandService;

    public DeviceControlController(DeviceCommandService deviceCommandService) {
        this.deviceCommandService = deviceCommandService;
    }

    @GetMapping("/command")
    public Result<Map<String, Object>> command(@RequestParam("greenhouseId") String greenhouseId,
                                               @RequestParam("device") String device,
                                               @RequestParam("turnOn") Boolean turnOn) {
        try {
            Map<String, Object> data = deviceCommandService.buildAndSendCommand(greenhouseId, device, turnOn);
            return Result.success("指令发送成功", data);   // 补全 message 参数
        } catch (Exception e) {
            return Result.error(500, e.getMessage());    // 使用正确的参数顺序和类型
        }
    }
}
