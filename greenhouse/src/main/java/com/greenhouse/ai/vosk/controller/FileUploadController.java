package com.greenhouse.ai.vosk.controller;

import com.greenhouse.common.result.Result;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

@Slf4j
@RestController
@RequestMapping("/api/agent")
@Tag(name = "AI 文件上传", description = "AI 助手文件上传处理接口")
public class FileUploadController {

    @Value("${app.upload.dir:/app/uploads}")
    private String uploadDir;

    @PostMapping("/upload")
    @Operation(summary = "上传文件", description = "上传文档或图片供 AI 助手分析处理")
    public Result<Map<String, Object>> upload(@RequestParam("file") MultipartFile file) {
        if (file.isEmpty()) {
            return Result.error(400, "文件不能为空");
        }

        String originalName = file.getOriginalFilename();
        long size = file.getSize();
        long maxSize = 20 * 1024 * 1024;

        if (size > maxSize) {
            return Result.error(400, "文件过大，最大支持 20MB");
        }

        String ext = "";
        if (originalName != null && originalName.contains(".")) {
            ext = originalName.substring(originalName.lastIndexOf("."));
        }
        String savedName = UUID.randomUUID().toString() + ext;

        try {
            Path uploadPath = Paths.get(uploadDir);
            if (!Files.exists(uploadPath)) {
                Files.createDirectories(uploadPath);
            }
            Path targetPath = uploadPath.resolve(savedName);
            file.transferTo(targetPath.toFile());

            Map<String, Object> result = new HashMap<>();
            result.put("text", "已收到文件「" + originalName + "」(" + formatSize(size) + ")，AI 后续将支持文件内容分析。");
            result.put("fileName", originalName);
            result.put("savedName", savedName);
            result.put("size", size);

            log.info("文件上传成功: name={}, size={}, saved={}", originalName, size, savedName);

            return Result.success(result);
        } catch (IOException e) {
            log.error("文件保存失败: {}", e.getMessage());
            return Result.error(500, "文件保存失败：" + e.getMessage());
        }
    }

    private String formatSize(long bytes) {
        if (bytes < 1024) return bytes + "B";
        if (bytes < 1024 * 1024) return String.format("%.1fKB", bytes / 1024.0);
        return String.format("%.1fMB", bytes / (1024.0 * 1024));
    }
}
