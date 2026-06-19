package com.greenhouse.auth;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.greenhouse.common.result.Result;
import com.greenhouse.entity.SysUser;
import com.greenhouse.mapper.SysUserMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/admin")
public class AdminUserController {

    @Autowired
    private SysUserMapper sysUserMapper;

    private boolean isAdmin(Long userId) {
        if (userId == null) return false;
        SysUser u = sysUserMapper.selectById(userId);
        return u != null && "admin".equals(u.getRole());
    }

    @GetMapping("/users")
    public Result<Map<String, Object>> listUsers(
            @RequestParam(required = false) String username,
            @RequestParam(required = false) String role,
            @RequestParam(required = false) Integer isActive,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestAttribute(value = "currentUserId", required = false) Long currentUserId) {
        if (!isAdmin(currentUserId)) return Result.error(403, "需要管理员权限");
        LambdaQueryWrapper<SysUser> wrapper = new LambdaQueryWrapper<>();
        if (username != null && !username.isEmpty()) wrapper.like(SysUser::getUsername, username);
        if (role != null && !role.isEmpty()) wrapper.eq(SysUser::getRole, role);
        if (isActive != null) wrapper.eq(SysUser::getIsActive, isActive);
        wrapper.orderByDesc(SysUser::getCreateTime);
        long total = sysUserMapper.selectCount(wrapper);
        wrapper.last("LIMIT " + ((page - 1) * size) + "," + size);
        List<SysUser> records = sysUserMapper.selectList(wrapper);
        records.forEach(u -> u.setPassword(null));
        Map<String, Object> result = new HashMap<>();
        result.put("records", records);
        result.put("total", total);
        return Result.success(result);
    }

    @PutMapping("/users/{id}/role")
    public Result<Void> updateRole(@PathVariable Long id, @RequestBody Map<String, String> body,
                                   @RequestAttribute(value = "currentUserId", required = false) Long currentUserId) {
        if (!isAdmin(currentUserId)) return Result.error(403, "需要管理员权限");
        SysUser user = sysUserMapper.selectById(id);
        if (user == null) return Result.error(404, "用户不存在");
        user.setRole(body.get("role"));
        sysUserMapper.updateById(user);
        return Result.success(null);
    }

    @PutMapping("/users/{id}/status")
    public Result<Void> updateStatus(@PathVariable Long id, @RequestBody Map<String, Object> body,
                                     @RequestAttribute(value = "currentUserId", required = false) Long currentUserId) {
        if (!isAdmin(currentUserId)) return Result.error(403, "需要管理员权限");
        if (id.equals(currentUserId)) return Result.error(400, "不能禁用或操作自己的账号");
        SysUser user = sysUserMapper.selectById(id);
        if (user == null) return Result.error(404, "用户不存在");

        // 定时禁用/启用
        String scheduledTime = (String) body.get("scheduledTime");
        if (scheduledTime != null && !scheduledTime.isEmpty()) {
            user.setScheduledTime(LocalDateTime.parse(scheduledTime, DateTimeFormatter.ISO_DATE_TIME));
            user.setScheduledAction(body.get("isActive") != null ? ((Number) body.get("isActive")).intValue() : null);
            sysUserMapper.updateById(user);
            return Result.success(null);
        }

        user.setIsActive(body.get("isActive") != null ? ((Number) body.get("isActive")).intValue() : null);
        user.setScheduledTime(null);
        user.setScheduledAction(null);
        sysUserMapper.updateById(user);
        return Result.success(null);
    }

    @DeleteMapping("/users/{id}")
    public Result<Void> deleteUser(@PathVariable Long id,
                                   @RequestAttribute(value = "currentUserId", required = false) Long currentUserId) {
        if (!isAdmin(currentUserId)) return Result.error(403, "需要管理员权限");
        if (id.equals(currentUserId)) return Result.error(400, "不能删除自己的账号");
        sysUserMapper.deleteById(id);
        return Result.success(null);
    }
}
