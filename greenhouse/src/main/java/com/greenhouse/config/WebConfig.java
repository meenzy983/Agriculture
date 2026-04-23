package com.greenhouse.config;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class WebConfig implements WebMvcConfigurer {

    @Autowired
    private JwtInterceptor jwtInterceptor;

    @Override
    public void addCorsMappings(CorsRegistry registry) {
        registry.addMapping("/**")
                .allowedOriginPatterns("*")
                .allowedMethods("GET", "POST", "PUT", "DELETE", "OPTIONS")
                .allowedHeaders("*")
                .maxAge(3600);
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(jwtInterceptor)
                // 1. 拦截哪些路径？ (拦截所有 /api/ 开头的业务请求)
                .addPathPatterns("/api/**")

                // 2. 放行哪些路径？
                .excludePathPatterns(
                        // 人脸认证接口（需公开访问）
                        "/api/face/login",
                        "/api/face/register",
                        // Vosk 语音服务接口（供硬件设备调用，无需JWT）
                        "/api/asr/**",
                        "/api/tts/**",
                        "/api/agent/**",
                        "/api/microphone/**",
                        "/api/health"
                );
    }
}
