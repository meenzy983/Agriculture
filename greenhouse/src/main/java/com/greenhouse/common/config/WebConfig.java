package com.greenhouse.common.config;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.io.File;

@Configuration
public class WebConfig implements WebMvcConfigurer {

    @Autowired
    private JwtInterceptor jwtInterceptor;

    @Autowired
    private RateLimitInterceptor rateLimitInterceptor;

    @Autowired
    private CorsOriginProvider corsOriginProvider;

    @Override
    public void addCorsMappings(CorsRegistry registry) {
        String[] origins = corsOriginProvider.getAllowedOriginPatterns();

        registry.addMapping("/**")
                .allowedOriginPatterns(origins)
                .allowedMethods("GET", "POST", "PUT", "DELETE", "OPTIONS")
                .allowedHeaders("*")
                .allowCredentials(true)
                .maxAge(3600);
    }

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        String staticPath = System.getProperty("static.path", "/app/static");
        File staticDir = new File(staticPath);
        if (staticDir.exists()) {
            registry.addResourceHandler("/**")
                    .addResourceLocations("file:" + staticPath + "/")
                    .resourceChain(false);
        }
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        // 速率限制首先执行
        registry.addInterceptor(rateLimitInterceptor)
                .addPathPatterns("/api/**")
                .order(1);

        registry.addInterceptor(jwtInterceptor)
                .order(2)
                .addPathPatterns("/api/**")
                .excludePathPatterns(
                        "/api/face/login",
                        "/api/face/register",
                        "/api/auth/**",
                        "/api/captcha/**",
                        "/api/health",
                        "/api/sensor/export",
                        "/swagger-ui/**",
                        "/v3/api-docs/**"
                );
    }
}
