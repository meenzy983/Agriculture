package com.greenhouse.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.greenhouse.common.result.Result;
import com.greenhouse.entity.Warning;
import com.greenhouse.mapper.WarningMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/warning")
public class WarningController {

    @Autowired
    private WarningMapper warningMapper;

    @GetMapping("/list")
    public Result<Map<String, Object>> list(
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String deviceName,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size) {
        // 参数兜底：page 从 1 开始，size 上限 100
        int safePage = Math.max(page, 1);
        int safeSize = Math.min(Math.max(size, 1), 100);
        LambdaQueryWrapper<Warning> wrapper = new LambdaQueryWrapper<>();
        if (status != null && !status.isEmpty()) wrapper.eq(Warning::getStatus, status);
        if (deviceName != null && !deviceName.isEmpty()) wrapper.like(Warning::getDeviceName, deviceName);
        wrapper.orderByDesc(Warning::getTime);
        long total = warningMapper.selectCount(wrapper);
        wrapper.last("LIMIT " + ((safePage - 1) * safeSize) + "," + safeSize);
        List<Warning> records = warningMapper.selectList(wrapper);
        Map<String, Object> result = new HashMap<>();
        result.put("records", records);
        result.put("total", total);
        return Result.success(result);
    }

    @PutMapping("/{id}/acknowledge")
    public Result<Void> acknowledge(@PathVariable Long id) {
        Warning w = warningMapper.selectById(id);
        if (w == null) return Result.error(404, "告警不存在");
        w.setStatus("acknowledged");
        warningMapper.updateById(w);
        return Result.success(null);
    }

    @PutMapping("/{id}/resolve")
    public Result<Void> resolve(@PathVariable Long id) {
        Warning w = warningMapper.selectById(id);
        if (w == null) return Result.error(404, "告警不存在");
        w.setStatus("resolved");
        w.setResolvedTime(LocalDateTime.now());
        warningMapper.updateById(w);
        return Result.success(null);
    }
}
