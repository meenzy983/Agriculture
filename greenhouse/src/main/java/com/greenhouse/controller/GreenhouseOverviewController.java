package com.greenhouse.controller;

import com.greenhouse.common.result.Result;
import com.greenhouse.dto.response.GreenhouseOverviewResponse;
import com.greenhouse.service.GreenhouseOverviewService;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
public class GreenhouseOverviewController {
    private final GreenhouseOverviewService greenhouseOverviewService;

    public GreenhouseOverviewController(GreenhouseOverviewService greenhouseOverviewService) {
        this.greenhouseOverviewService = greenhouseOverviewService;
    }

    @GetMapping("/overview")
    public Result<List<GreenhouseOverviewResponse>> overview() {
        try {
            return Result.success(greenhouseOverviewService.getOverview());
        } catch (Exception e) {
            return Result.error("error: 数据库查询失败", null);
        }
    }
}
