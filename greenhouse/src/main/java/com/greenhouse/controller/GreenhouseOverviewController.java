package com.greenhouse.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.greenhouse.common.result.Result;
import com.greenhouse.dto.response.GreenhouseOverviewResponse;
import com.greenhouse.entity.DeviceBind;
import com.greenhouse.entity.Greenhouse;
import com.greenhouse.mapper.DeviceBindMapper;
import com.greenhouse.mapper.GreenhouseMapper;
import com.greenhouse.service.CacheService;
import com.greenhouse.service.GreenhouseOverviewService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api")
@Tag(name = "大棚管理", description = "大棚列表、概览及CRUD")
public class GreenhouseOverviewController {
    private final GreenhouseOverviewService greenhouseOverviewService;
    private final CacheService cacheService;
    private final GreenhouseMapper greenhouseMapper;
    private final DeviceBindMapper deviceBindMapper;

    public GreenhouseOverviewController(GreenhouseOverviewService service,
                                        CacheService cacheService,
                                        GreenhouseMapper greenhouseMapper,
                                        DeviceBindMapper deviceBindMapper) {
        this.greenhouseOverviewService = service;
        this.cacheService = cacheService;
        this.greenhouseMapper = greenhouseMapper;
        this.deviceBindMapper = deviceBindMapper;
    }

    @GetMapping("/overview")
    @Operation(summary = "获取大棚概览", description = "获取所有大棚的概览信息列表（含传感器状态）")
    public Result<List<GreenhouseOverviewResponse>> overview() {
        try {
            String key = cacheService.overviewKey();
            @SuppressWarnings("unchecked")
            List<GreenhouseOverviewResponse> cached = cacheService.get(key)
                    .map(v -> (List<GreenhouseOverviewResponse>) v).orElse(null);
            if (cached != null) return Result.success("success", cached);

            List<GreenhouseOverviewResponse> data = greenhouseOverviewService.getOverview();
            cacheService.put(key, data, cacheService.overviewTtl());
            return Result.success("success", data);
        } catch (Exception e) {
            return Result.error(500, "error: 数据库查询失败");
        }
    }

    @GetMapping("/greenhouse/list")
    @Operation(summary = "大棚列表", description = "获取大棚主表列表（仅 ID 和名称）")
    public Result<List<Greenhouse>> listGreenhouses() {
        List<Greenhouse> list = greenhouseMapper.selectList(null);
        return Result.success("success", list);
    }

    @PostMapping("/greenhouse")
    @Operation(summary = "添加大棚", description = "添加新大棚，greenhouseId 和 name 必填")
    public Result<Greenhouse> addGreenhouse(@RequestBody Map<String, String> body) {
        String greenhouseId = body.get("greenhouseId");
        String name = body.get("name");
        if (greenhouseId == null || greenhouseId.isBlank() || name == null || name.isBlank()) {
            return Result.error(400, "greenhouseId 和 name 不能为空");
        }
        Long count = greenhouseMapper.selectCount(
                new LambdaQueryWrapper<Greenhouse>().eq(Greenhouse::getGreenhouseId, greenhouseId.trim()));
        if (count > 0) {
            return Result.error(409, "大棚ID已存在: " + greenhouseId);
        }
        Greenhouse gh = new Greenhouse();
        gh.setGreenhouseId(greenhouseId.trim());
        gh.setName(name.trim());
        greenhouseMapper.insert(gh);
        cacheService.delete(cacheService.overviewKey());
        return Result.success("大棚添加成功", gh);
    }

    @DeleteMapping("/greenhouse/{greenhouseId}")
    @Operation(summary = "删除大棚", description = "根据 greenhouseId 删除大棚及其绑定关系")
    public Result<Void> deleteGreenhouse(@PathVariable String greenhouseId) {
        int ghRows = greenhouseMapper.delete(
                new LambdaQueryWrapper<Greenhouse>().eq(Greenhouse::getGreenhouseId, greenhouseId));
        int bindRows = deviceBindMapper.delete(
                new LambdaQueryWrapper<DeviceBind>().eq(DeviceBind::getGreenhouseId, greenhouseId));
        cacheService.delete(cacheService.overviewKey());
        cacheService.delete(cacheService.sensorKey(greenhouseId));
        if (ghRows > 0 || bindRows > 0) {
            return Result.success("大棚删除成功", null);
        }
        return Result.error(404, "大棚不存在: " + greenhouseId);
    }
}
