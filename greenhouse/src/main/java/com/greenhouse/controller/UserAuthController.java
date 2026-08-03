package com.greenhouse.controller;

import com.greenhouse.service.UserAuthService;
import com.greenhouse.util.AuditLogger;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/auth")
@Tag(name = "用户认证", description = "注册、登录、邮箱验证、密码重置（无需Token）")
public class UserAuthController {

    @Autowired
    private UserAuthService userAuthService;

    @PostMapping("/send-code")
    @Operation(summary = "发送邮箱验证码", description = "向指定邮箱发送6位数字验证码，有效期5分钟。需通过算术验证码。")
    public Map<String, Object> sendCode(@RequestBody Map<String, String> body) {
        String email = body.get("email");
        String captchaId = body.get("captchaId");
        String captchaAnswer = body.get("captchaAnswer");
        if (email == null || email.isEmpty()) return Map.of("code", 400, "message", "邮箱不能为空");
        return userAuthService.sendVerifyCode(email, captchaId, captchaAnswer);
    }

    @PostMapping("/verify-code")
    @Operation(summary = "验证邮箱验证码")
    public Map<String, Object> verifyCode(@RequestBody Map<String, String> body) {
        String email = body.get("email");
        String code = body.get("code");
        boolean ok = userAuthService.verifyCode(email, code);
        return ok ? Map.of("code", 200, "message", "验证成功")
                  : Map.of("code", 400, "message", "验证码错误或已过期");
    }

    @PostMapping("/register")
    @Operation(summary = "用户注册", description = "通过邮箱注册新用户，需算术验证码 + 邮箱验证码")
    public Map<String, Object> register(@RequestBody Map<String, String> body) {
        String username = body.get("username");
        String email = body.get("email");
        String password = body.get("password");
        String nickname = body.get("nickname");
        String code = body.get("code");
        String captchaId = body.get("captchaId");
        String captchaAnswer = body.get("captchaAnswer");
        if (username == null || email == null || password == null) {
            return Map.of("code", 400, "message", "用户名、邮箱、密码不能为空");
        }
        return userAuthService.register(username, email, password, nickname, code, captchaId, captchaAnswer);
    }

    @PostMapping("/login")
    @Operation(summary = "用户登录", description = "用户名密码登录，需算术验证码")
    public Map<String, Object> login(@RequestBody Map<String, String> body,
                                      HttpServletRequest request) {
        String username = body.get("username");
        String password = body.get("password");
        String captchaId = body.get("captchaId");
        String captchaAnswer = body.get("captchaAnswer");
        if (username == null || password == null) {
            return Map.of("code", 400, "message", "用户名和密码不能为空");
        }
        Map<String, Object> result = userAuthService.login(username, password, captchaId, captchaAnswer);
        boolean success = Boolean.TRUE.equals(result.get("success"));
        String reason = success ? "OK" : (String) result.getOrDefault("message", "unknown");
        String ip = getClientIp(request);
        AuditLogger.logLoginAttempt(username, ip, success, reason);
        return result;
    }

    @PostMapping("/reset-password")
    @Operation(summary = "忘记密码", description = "通过邮箱验证码重置密码")
    public Map<String, Object> resetPassword(@RequestBody Map<String, String> body) {
        String email = body.get("email");
        String code = body.get("code");
        String newPassword = body.get("newPassword");
        if (email == null || code == null || newPassword == null) {
            return Map.of("code", 400, "message", "邮箱、验证码、新密码不能为空");
        }
        return userAuthService.resetPassword(email, code, newPassword);
    }

    @PutMapping("/profile")
    @Operation(summary = "修改个人信息", description = "修改昵称或密码（需JWT）")
    public Map<String, Object> updateProfile(@RequestBody Map<String, String> body,
                                              HttpServletRequest request) {
        // 直接从 Authorization header 解析 JWT（因为 /api/auth/ 被排除在 JwtInterceptor 之外）
        String auth = request.getHeader("Authorization");
        if (auth == null || !auth.startsWith("Bearer ")) {
            return Map.of("code", 401, "message", "未登录");
        }
        String token = auth.substring(7);
        Long userId = com.greenhouse.util.JwtUtils.getUserId(token);
        if (userId == null) return Map.of("code", 401, "message", "未登录");
        String nickname = body.get("nickname");
        String oldPassword = body.get("oldPassword");
        String newPassword = body.get("newPassword");
        return userAuthService.updateProfile(userId, nickname, oldPassword, newPassword);
    }

    private String getClientIp(HttpServletRequest request) {
        String xf = request.getHeader("X-Forwarded-For");
        if (xf != null && !xf.isEmpty()) return xf.split(",")[0].trim();
        String realIp = request.getHeader("X-Real-IP");
        if (realIp != null && !realIp.isEmpty()) return realIp;
        return request.getRemoteAddr();
    }
}
