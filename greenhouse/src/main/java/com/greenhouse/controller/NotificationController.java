package com.greenhouse.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.greenhouse.common.result.Result;
import com.greenhouse.entity.NotificationConfig;
import com.greenhouse.mapper.NotificationConfigMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/notification")
public class NotificationController {

    @Autowired
    private NotificationConfigMapper notificationConfigMapper;

    @GetMapping("/list")
    public Result<List<NotificationConfig>> list(@RequestAttribute(value = "currentUserId", required = false) Long userId) {
        LambdaQueryWrapper<NotificationConfig> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(NotificationConfig::getUserId, userId);
        return Result.success(notificationConfigMapper.selectList(wrapper));
    }

    @PostMapping("/save")
    public Result<Void> save(@RequestBody NotificationConfig config,
                             @RequestAttribute(value = "currentUserId", required = false) Long userId) {
        if (userId == null) {
            return Result.error(401, "请先登录");
        }
        if (config.getId() != null) {
            // 防越权：只能修改属于自己的通知配置
            NotificationConfig existing = notificationConfigMapper.selectById(config.getId());
            if (existing == null || !userId.equals(existing.getUserId())) {
                return Result.error(404, "配置不存在");
            }
        }
        config.setUserId(userId);
        if (config.getId() == null) {
            notificationConfigMapper.insert(config);
        } else {
            notificationConfigMapper.updateById(config);
        }
        return Result.success(null);
    }

    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id,
                               @RequestAttribute(value = "currentUserId", required = false) Long userId) {
        NotificationConfig config = notificationConfigMapper.selectById(id);
        if (config == null || !config.getUserId().equals(userId)) return Result.error(404, "配置不存在");
        notificationConfigMapper.deleteById(id);
        return Result.success(null);
    }
}
