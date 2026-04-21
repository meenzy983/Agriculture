package com.greenhouse.controller; // 替换为你实际的包名

import cn.smartjavaai.common.entity.R;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import com.greenhouse.service.FaceRecService;

import java.util.Map;

@RestController
@RequestMapping("/api/face")
public class FaceAuthController {

    @Autowired
    private FaceRecService faceRecService;

    /**
     * API: 人脸注册
     * 场景：管理员在后台录入新员工/新用户的人脸
     */
    @PostMapping("/register")
    public R<String> register(@RequestParam("file") MultipartFile file,
                              @RequestParam("name") String name,
                              @RequestParam("age") String age) {
        // 直接调用你写好的极其严谨的带活体检测的注册逻辑
        return faceRecService.registerFace(file, name, age);
    }

    /**
     * API: 人脸登录
     * 场景：前端唤起摄像头截取一帧画面传过来，进行比对登录
     */
    @PostMapping("/login")
    public R<Map<String, Object>> login(@RequestParam("file") MultipartFile file) {
        return faceRecService.loginByFace(file);
    }
}