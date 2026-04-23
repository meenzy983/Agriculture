package com.greenhouse.controller;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import com.greenhouse.service.FaceRecService;

import java.util.Map;

@CrossOrigin // 允许前端网页跨域请求
@RestController
@RequestMapping("/api/face")
public class FaceAuthController {

    @Autowired
    private FaceRecService faceRecService;

    @PostMapping("/register")
    public Map<String, Object> register(@RequestParam("file") MultipartFile file,
                                        @RequestParam("name") String name,
                                        @RequestParam(value = "age", required = false) String age) {
        return faceRecService.registerFace(file, name, age);
    }

    @PostMapping("/login")
    public Map<String, Object> login(@RequestParam("file") MultipartFile file) {
        return faceRecService.loginByFace(file);
    }

    @PostMapping("/remove")
    public Map<String, Object> removeFace(@RequestParam("faceId") String faceId) {
        return faceRecService.removeFace(faceId);
    }
}