package com.greenhouse.controller;

import com.greenhouse.common.result.Result;
import com.greenhouse.util.JwtUtils;
import com.greenhouse.entity.FaceInfo;
import com.greenhouse.mapper.FaceInfoMapper;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import com.greenhouse.service.FaceRecService;
import jakarta.servlet.http.HttpServletRequest;

import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/face")
@Tag(name = "人脸识别", description = "人脸识别登录、注册接口（无需Token）")
public class FaceAuthController {

    @Autowired
    private FaceRecService faceRecService;

    @Autowired
    private FaceInfoMapper faceInfoMapper;

    private static final long MAX_FILE_SIZE = 10 * 1024 * 1024; // 10MB
    private static final String[] ALLOWED_CONTENT_TYPES = {
        "image/jpeg", "image/png", "image/bmp", "image/webp"
    };

    private boolean isValidImage(MultipartFile file) {
        if (file == null || file.isEmpty()) return false;
        if (file.getSize() > MAX_FILE_SIZE) return false;
        String contentType = file.getContentType();
        if (contentType == null) return false;
        for (String allowed : ALLOWED_CONTENT_TYPES) {
            if (allowed.equals(contentType)) return true;
        }
        return false;
    }

    @PostMapping("/register")
    @Operation(summary = "人脸注册", description = "上传人脸照片进行注册，支持JPG/PNG/BMP/WebP格式，最大10MB")
    public Map<String, Object> register(
            @Parameter(description = "人脸照片", required = true) @RequestParam("file") MultipartFile file,
            @Parameter(description = "姓名", required = true) @RequestParam("name") String name,
            @Parameter(description = "年龄") @RequestParam(value = "age", required = false) String age,
            HttpServletRequest request) {
        if (!isValidImage(file)) {
            return Map.of("code", 400, "message", "无效的图片文件：仅支持 JPG/PNG/BMP/WebP，且文件不超过10MB");
        }
        Map<String, Object> result = faceRecService.registerFace(file, name, age);
        // 如果带了JWT，将人脸关联到当前用户
        String auth = request.getHeader("Authorization");
        if (auth != null && auth.startsWith("Bearer ")) {
            Long userId = JwtUtils.getUserId(auth.substring(7));
            if (userId != null && result.getOrDefault("code", 0).equals(200)) {
                com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<FaceInfo> w = new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<>();
                w.eq(FaceInfo::getUsername, name);
                w.orderByDesc(FaceInfo::getCreateTime);
                w.last("LIMIT 1");
                FaceInfo fi = faceInfoMapper.selectOne(w);
                if (fi != null) {
                    fi.setUserId(userId);
                    faceInfoMapper.updateById(fi);
                }
            }
        }
        return result;
    }

    @PostMapping("/login")
    @Operation(summary = "人脸识别登录", description = "通过人脸照片进行身份验证登录")
    public Map<String, Object> login(
            @Parameter(description = "人脸照片", required = true) @RequestParam("file") MultipartFile file) {
        if (!isValidImage(file)) {
            return Map.of("code", 400, "message", "无效的图片文件：仅支持 JPG/PNG/BMP/WebP，且文件不超过10MB");
        }
        return faceRecService.loginByFace(file);
    }

    @PostMapping("/remove")
    @Operation(summary = "删除人脸记录", description = "删除指定的人脸注册记录")
    public Map<String, Object> removeFace(
            @Parameter(description = "人脸记录ID", required = true) @RequestParam("faceId") String faceId,
            @Parameter(description = "JWT Token") @RequestHeader(value = "Authorization", required = false) String authHeader) {
        Long currentUserId = null;
        String tokenFaceId = null;
        if (authHeader != null && authHeader.startsWith("Bearer ")) {
            String token = authHeader.substring(7);
            currentUserId = JwtUtils.getUserId(token);
            tokenFaceId = JwtUtils.getFaceId(token);
        }
        return faceRecService.removeFace(faceId, currentUserId, tokenFaceId);
    }

    @GetMapping("/list")
    @Operation(summary = "获取当前用户的人脸列表", description = "返回当前用户已注册的人脸（需JWT）")
    public Result<List<Map<String, Object>>> list(
            @RequestAttribute(value = "currentUserId", required = false) Long currentUserId) {
        // 人脸登录 token 不带 userId，无法确认归属，直接返回空列表，避免泄露全量人脸
        if (currentUserId == null) {
            return Result.success(Collections.emptyList());
        }
        com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<FaceInfo> w =
                new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<>();
        w.eq(FaceInfo::getUserId, currentUserId);
        List<FaceInfo> faces = faceInfoMapper.selectList(w);
        List<Map<String, Object>> result = faces.stream().map(f -> {
            Map<String, Object> m = new HashMap<>();
            m.put("faceId", f.getFaceId());
            m.put("username", f.getUsername());
            m.put("age", f.getAge());
            m.put("createTime", f.getCreateTime());
            return m;
        }).collect(Collectors.toList());
        return Result.success(result);
    }
}
