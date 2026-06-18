package com.greenhouse.auth;

import com.greenhouse.common.service.CaptchaService;
import io.swagger.v3.oas.annotations.Operation;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/captcha")
public class CaptchaController {

    private final CaptchaService captchaService;

    public CaptchaController(CaptchaService captchaService) {
        this.captchaService = captchaService;
    }

    @GetMapping
    @Operation(summary = "获取图形验证码")
    public Map<String, Object> getCaptcha() {
        var r = captchaService.generate();
        return Map.of("code", 200, "data", Map.of("captchaId", r.id(), "image", r.image()));
    }

    @PostMapping("/verify")
    @Operation(summary = "校验验证码")
    public Map<String, Object> verify(@RequestBody Map<String, String> body) {
        String id = body.get("captchaId");
        String answer = body.get("answer");
        boolean ok = captchaService.verify(id, answer);
        return ok ? Map.of("code", 200, "message", "验证通过")
                  : Map.of("code", 400, "message", "验证码错误或已过期");
    }
}
