package com.greenhouse.controller;

import com.greenhouse.common.result.Result;
import com.greenhouse.dto.response.GreenhouseOverviewResponse;
import com.greenhouse.service.GreenhouseOverviewService;
import java.util.List;

import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@CrossOrigin(origins = "*")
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
            List<GreenhouseOverviewResponse> data = greenhouseOverviewService.getOverview();
            return Result.success("success", data);  // 补全 message 参数
        } catch (Exception e) {
            return Result.error(500, "error: 数据库查询失败");  // 正确使用 error(code, message)
        }
    }
}
