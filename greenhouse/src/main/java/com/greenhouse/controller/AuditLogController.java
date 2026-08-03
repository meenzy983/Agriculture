package com.greenhouse.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.greenhouse.common.result.Result;
import com.greenhouse.entity.AuditLog;
import com.greenhouse.entity.SysUser;
import com.greenhouse.mapper.AuditLogMapper;
import com.greenhouse.mapper.SysUserMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/audit")
public class AuditLogController {

    @Autowired
    private AuditLogMapper auditLogMapper;

    @Autowired
    private SysUserMapper sysUserMapper;

    @GetMapping("/list")
    public Result<Map<String, Object>> list(
            @RequestParam(required = false) String type,
            @RequestParam(required = false) String username,
            @RequestParam(required = false) String startTime,
            @RequestParam(required = false) String endTime,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestAttribute(value = "currentUserId", required = false) Long currentUserId,
            @RequestAttribute(value = "currentUsername", required = false) String currentUsername) {
        // 参数兜底：page 从 1 开始，size 上限 100
        int safePage = Math.max(page, 1);
        int safeSize = Math.min(Math.max(size, 1), 100);

        // 管理员看全部，普通用户只看自己的
        boolean isAdmin = false;
        if (currentUserId != null) {
            SysUser u = sysUserMapper.selectById(currentUserId);
            isAdmin = u != null && "admin".equals(u.getRole());
        }
        LambdaQueryWrapper<AuditLog> wrapper = new LambdaQueryWrapper<>();
        if (type != null && !type.isEmpty()) wrapper.eq(AuditLog::getType, type);
        if (!isAdmin) {
            // 普通用户只能看自己的日志（人脸登录用户 userId 为 null，改用 username 过滤）
            String self = currentUsername;
            if (!StringUtils.hasText(self) && currentUserId != null) {
                SysUser u = sysUserMapper.selectById(currentUserId);
                if (u != null) self = u.getUsername();
            }
            if (StringUtils.hasText(self)) {
                wrapper.eq(AuditLog::getUsername, self);
            }
        } else if (username != null && !username.isEmpty()) {
            // 管理员可以筛选指定用户
            wrapper.eq(AuditLog::getUsername, username);
        }
        if (startTime != null && !startTime.isEmpty()) {
            wrapper.ge(AuditLog::getCreateTime, LocalDateTime.parse(startTime, DateTimeFormatter.ISO_DATE_TIME));
        }
        if (endTime != null && !endTime.isEmpty()) {
            wrapper.le(AuditLog::getCreateTime, LocalDateTime.parse(endTime, DateTimeFormatter.ISO_DATE_TIME));
        }
        wrapper.orderByDesc(AuditLog::getCreateTime);
        long total = auditLogMapper.selectCount(wrapper);
        wrapper.last("LIMIT " + ((safePage - 1) * safeSize) + "," + safeSize);
        List<AuditLog> records = auditLogMapper.selectList(wrapper);
        Map<String, Object> result = new HashMap<>();
        result.put("records", records);
        result.put("total", total);
        return Result.success(result);
    }
}
