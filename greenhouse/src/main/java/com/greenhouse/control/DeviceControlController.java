package com.greenhouse.control;

import com.greenhouse.common.result.Result;
import com.greenhouse.common.util.AuditLogger;
import com.greenhouse.common.util.JwtUtils;
import com.greenhouse.control.DeviceCommandService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;

import java.util.List;
import java.util.Map;

import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/device")
@Tag(name = "设备控制", description = "IoT设备远程控制接口")
public class DeviceControlController {
    private final DeviceCommandService deviceCommandService;
    private static final List<String> ALLOWED_DEVICES = List.of("Light", "Motor", "Pump", "Curtain");

    public DeviceControlController(DeviceCommandService deviceCommandService) {
        this.deviceCommandService = deviceCommandService;
    }

    @PostMapping("/command")
    @Operation(summary = "发送设备控制指令", description = "通过MQTT向指定大棚的设备发送开/关指令")
    public Result<Map<String, Object>> command(
            @Parameter(description = "大棚ID", required = true) @RequestParam("greenhouseId") String greenhouseId,
            @Parameter(description = "设备名称 (Light/Motor/Pump/Curtain)", required = true) @RequestParam("device") String device,
            @Parameter(description = "是否开启", required = true) @RequestParam("turnOn") Boolean turnOn,
            HttpServletRequest request) {
        // 设备名白名单校验
        if (!ALLOWED_DEVICES.contains(device)) {
            return Result.error(400, "无效设备名，仅支持: " + String.join(", ", ALLOWED_DEVICES));
        }

        try {
            Map<String, Object> data = deviceCommandService.buildAndSendCommand(greenhouseId, device, turnOn);
            String username = extractUsername(request);
            String ip = getClientIp(request);
            AuditLogger.logDeviceControl(username, greenhouseId, device, turnOn ? "ON" : "OFF");
            return Result.success("指令发送成功", data);
        } catch (Exception e) {
            return Result.error(500, e.getMessage());
        }
    }

    private String extractUsername(HttpServletRequest request) {
        String token = request.getHeader("Authorization");
        if (token != null && token.startsWith("Bearer ")) {
            return JwtUtils.verifyToken(token.substring(7));
        }
        return "unknown";
    }

    private String getClientIp(HttpServletRequest request) {
        String xf = request.getHeader("X-Forwarded-For");
        if (xf != null && !xf.isEmpty()) return xf.split(",")[0].trim();
        String realIp = request.getHeader("X-Real-IP");
        if (realIp != null && !realIp.isEmpty()) return realIp;
        return request.getRemoteAddr();
    }
}
