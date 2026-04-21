package com.greenhouse.config;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class WebConfig implements WebMvcConfigurer {

    @Autowired
    private JwtInterceptor jwtInterceptor;

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(jwtInterceptor)
                // 1. 拦截哪些路径？ (拦截所有 /api/ 开头的业务请求)
                .addPathPatterns("/api/**")

                // 2. 放行哪些路径？ (不拦截人脸登录、人脸注册)
                // ⚠️ 极其重要：如果把登录接口也拦截了，就会陷入“死锁”！
                .excludePathPatterns(
                        "/api/face/login",
                        "/api/face/register"
                );
    }
}