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
            return Result.success(data);
        } catch (Exception e) {
            return Result.error(e.getMessage(), new LinkedHashMap<>());
        }
    }
}
