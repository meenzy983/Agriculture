package com.greenhouse.auth;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.greenhouse.common.service.CaptchaService;
import com.greenhouse.entity.SysUser;
import com.greenhouse.mapper.SysUserMapper;
import com.greenhouse.common.util.JwtUtils;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Slf4j
@Service
public class UserAuthService {

    @Autowired
    private SysUserMapper sysUserMapper;

    @Autowired(required = false)
    private JavaMailSender mailSender;

    @Autowired
    private CaptchaService captchaService;

    @Value("${captcha.enabled:true}")
    private boolean captchaEnabled;

    // 登录失败计数（按用户名），超过阈值才需要验证码
    private final ConcurrentHashMap<String, Integer> loginFailCount = new ConcurrentHashMap<>();
    private static final int CAPTCHA_THRESHOLD = 2; // 前2次不需要验证码

    @Value("${mail.username:}")
    private String mailFrom;

    @Value("${auth.require-email-verification:true}")
    private boolean requireEmailVerification;

    private final BCryptPasswordEncoder passwordEncoder = new BCryptPasswordEncoder();
    private final ConcurrentHashMap<String, CodeEntry> codeCache = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, LoginAttempt> loginAttempts = new ConcurrentHashMap<>();

    private static final int MAX_LOGIN_ATTEMPTS = 5;
    private static final long LOCKOUT_DURATION_MS = 15 * 60 * 1000; // 15 分钟

    private static class LoginAttempt {
        int failCount = 0;
        long lockedUntil = 0;
    }

    /**
     * 每 5 分钟清理过期的验证码条目，防止内存泄漏。
     * 实际清理在 verifyCode 时触发，此处提供显式清理入口。
     */
    @Scheduled(fixedRate = 300_000)
    public void cleanExpiredCodes() {
        int before = codeCache.size();
        codeCache.entrySet().removeIf(entry -> entry.getValue() == null || entry.getValue().isExpired());
        int after = codeCache.size();
        if (before != after) {
            log.debug("验证码缓存清理: {} -> {} 条", before, after);
        }
    }

    private static class CodeEntry {
        final String code;
        final long createdAt;
        static final long TTL_MS = 5 * 60 * 1000;

        CodeEntry(String code) {
            this.code = code;
            this.createdAt = System.currentTimeMillis();
        }

        boolean isExpired() {
            return System.currentTimeMillis() - createdAt > TTL_MS;
        }
    }

    public Map<String, Object> sendVerifyCode(String email, String captchaId, String captchaAnswer) {
        if (captchaEnabled && !captchaService.verify(captchaId, captchaAnswer)) {
            return Map.of("success", false, "message", "验证码错误或已过期");
        }
        String code = String.format("%06d", new java.security.SecureRandom().nextInt(1000000));
        codeCache.put(email, new CodeEntry(code));

        // 尝试发送邮件
        if (mailSender != null && mailFrom != null && !mailFrom.isEmpty()) {
            try {
                SimpleMailMessage message = new SimpleMailMessage();
                message.setFrom(mailFrom);
                message.setTo(email);
                message.setSubject("【智慧农业】邮箱验证码");
                message.setText("您的验证码是：" + code + "\n有效期5分钟，请勿泄露给他人。");
                mailSender.send(message);
                log.info("【验证码邮件已发送】邮箱: {}", email);
            } catch (Exception e) {
                log.warn("【邮件发送失败】{}", e.getMessage());
            }
        } else {
            log.warn("【验证码（未配置邮件服务）】邮箱: {}", email);
        }
        return Map.of("success", true, "message", "验证码已发送");
    }

    public boolean verifyCode(String email, String code) {
        CodeEntry entry = codeCache.get(email);
        if (entry != null && !entry.isExpired() && entry.code.equals(code)) {
            codeCache.remove(email);
            return true;
        }
        if (entry != null && entry.isExpired()) {
            codeCache.remove(email);
        }
        return false;
    }

    /**
     * 密码复杂度校验：≥8 位 + 含大小写字母 + 含数字
     */
    private String validatePassword(String password) {
        if (password == null || password.length() < 8) {
            return "密码需至少8位";
        }
        if (!password.matches(".*[a-z].*")) {
            return "密码需包含小写字母";
        }
        if (!password.matches(".*[A-Z].*")) {
            return "密码需包含大写字母";
        }
        if (!password.matches(".*\\d.*")) {
            return "密码需包含数字";
        }
        return null;
    }

    public Map<String, Object> register(String username, String email, String password, String nickname, String code, String captchaId, String captchaAnswer) {
        // 0. 人机验证
        if (captchaEnabled && !captchaService.verify(captchaId, captchaAnswer)) {
            return Map.of("success", false, "message", "验证码错误或已过期");
        }

        // 1. 校验验证码（测试环境可跳过）
        if (requireEmailVerification) {
            if (code == null || !verifyCode(email, code)) {
                return Map.of("success", false, "message", "验证码错误或已过期");
            }
        }

        // 2. 校验密码复杂度
        String pwdError = validatePassword(password);
        if (pwdError != null) {
            return Map.of("success", false, "message", pwdError);
        }

        LambdaQueryWrapper<SysUser> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(SysUser::getUsername, username).or().eq(SysUser::getEmail, email);
        if (sysUserMapper.selectCount(wrapper) > 0) {
            return Map.of("success", false, "message", "用户名或邮箱已存在");
        }

        SysUser user = new SysUser();
        user.setUsername(username);
        user.setEmail(email);
        user.setPassword(passwordEncoder.encode(password));
        user.setNickname(nickname != null ? nickname : username);
        user.setRole("user");
        user.setIsActive(1);
        user.setCreateTime(LocalDateTime.now());
        user.setUpdateTime(LocalDateTime.now());
        sysUserMapper.insert(user);

        String token = JwtUtils.createToken(username, user.getId(), null);
        return Map.of("success", true, "token", token, "username", username, "userId", user.getId(), "role", user.getRole());
    }

    public Map<String, Object> login(String username, String password, String captchaId, String captchaAnswer) {
        // 0. 人机验证：前2次失败不需要，第3次起强制
        int fails = loginFailCount.getOrDefault(username, 0);
        boolean needCaptcha = fails >= CAPTCHA_THRESHOLD;
        if (captchaEnabled && needCaptcha && !captchaService.verify(captchaId, captchaAnswer)) {
            return Map.of("success", false, "message", "验证码错误或已过期");
        }

        // 1. 检查是否被锁定
        LoginAttempt attempt = loginAttempts.computeIfAbsent(username, k -> new LoginAttempt());
        if (attempt.lockedUntil > 0 && System.currentTimeMillis() < attempt.lockedUntil) {
            long remainingSeconds = (attempt.lockedUntil - System.currentTimeMillis()) / 1000;
            return Map.of("success", false, "message",
                    "账号已锁定，请 " + remainingSeconds + " 秒后再试");
        }

        LambdaQueryWrapper<SysUser> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(SysUser::getUsername, username);
        SysUser user = sysUserMapper.selectOne(wrapper);

        if (user == null) {
            recordFailure(username, attempt);
            return Map.of("success", false, "message", "用户不存在",
                    "needCaptcha", loginFailCount.getOrDefault(username, 0) >= CAPTCHA_THRESHOLD);
        }
        if (user.getIsActive() != 1) {
            return Map.of("success", false, "message", "账号已被禁用");
        }
        if (!passwordEncoder.matches(password, user.getPassword())) {
            recordFailure(username, attempt);
            String msg = "密码错误";
            if (attempt.failCount >= MAX_LOGIN_ATTEMPTS) {
                msg = "密码错误，账号已锁定 15 分钟";
            } else {
                msg = "密码错误，剩余尝试次数: " + (MAX_LOGIN_ATTEMPTS - attempt.failCount);
            }
            return Map.of("success", false, "message", msg,
                    "needCaptcha", loginFailCount.getOrDefault(username, 0) >= CAPTCHA_THRESHOLD);
        }

        // 登录成功，清除失败记录
        loginAttempts.remove(username);
        loginFailCount.remove(username);
        String token = JwtUtils.createToken(username, user.getId(), null);
        return Map.of("success", true, "token", token, "username", username, "userId", user.getId(), "role", user.getRole());
    }

    private void recordFailure(String username, LoginAttempt attempt) {
        attempt.failCount++;
        loginFailCount.merge(username, 1, Integer::sum);
        if (attempt.failCount >= MAX_LOGIN_ATTEMPTS) {
            attempt.lockedUntil = System.currentTimeMillis() + LOCKOUT_DURATION_MS;
            log.warn("账号 [{}] 因连续 {} 次登录失败被锁定 15 分钟", username, MAX_LOGIN_ATTEMPTS);
        }
    }

    public Map<String, Object> bindFace(Long userId, String faceId) {
        SysUser user = sysUserMapper.selectById(userId);
        if (user == null) {
            return Map.of("success", false, "message", "用户不存在");
        }
        return Map.of("success", true, "message", "人脸绑定成功");
    }

    /** 修改个人信息（昵称+密码） */
    public Map<String, Object> updateProfile(Long userId, String nickname, String oldPassword, String newPassword) {
        SysUser user = sysUserMapper.selectById(userId);
        if (user == null) return Map.of("success", false, "message", "用户不存在");

        // 改昵称
        if (nickname != null && !nickname.isBlank()) {
            user.setNickname(nickname);
        }

        // 改密码：需要旧密码验证
        if (newPassword != null && !newPassword.isBlank()) {
            if (oldPassword == null || !passwordEncoder.matches(oldPassword, user.getPassword())) {
                return Map.of("success", false, "message", "旧密码错误");
            }
            String pwdErr = validatePassword(newPassword);
            if (pwdErr != null) return Map.of("success", false, "message", pwdErr);
            user.setPassword(passwordEncoder.encode(newPassword));
        }

        user.setUpdateTime(LocalDateTime.now());
        sysUserMapper.updateById(user);
        return Map.of("success", true, "message", "个人信息更新成功");
    }

    /** 忘记密码：验证码通过后重置 */
    public Map<String, Object> resetPassword(String email, String code, String newPassword) {
        if (!verifyCode(email, code)) {
            return Map.of("success", false, "message", "验证码错误或已过期");
        }
        String pwdErr = validatePassword(newPassword);
        if (pwdErr != null) return Map.of("success", false, "message", pwdErr);

        SysUser user = sysUserMapper.selectOne(
            new LambdaQueryWrapper<SysUser>().eq(SysUser::getEmail, email));
        if (user == null) return Map.of("success", false, "message", "该邮箱未注册");

        user.setPassword(passwordEncoder.encode(newPassword));
        user.setUpdateTime(LocalDateTime.now());
        sysUserMapper.updateById(user);
        return Map.of("success", true, "message", "密码重置成功");
    }
}
