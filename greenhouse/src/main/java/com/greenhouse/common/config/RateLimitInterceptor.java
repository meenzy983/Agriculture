package com.greenhouse.common.config;

import com.alibaba.fastjson2.JSON;
import com.greenhouse.common.result.Result;
import io.github.bucket4j.Bandwidth;
import io.github.bucket4j.Bucket;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import java.time.Duration;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * API 速率限制拦截器。
 * 使用 Bucket4j 令牌桶算法，对不同端点设置不同的速率限制。
 * 设置 rate-limit.enabled=false 可禁用（用于测试）。
 */
@Component
public class RateLimitInterceptor implements HandlerInterceptor {

    @Value("${rate-limit.enabled:true}")
    private boolean enabled;

    // 不同端点的速率限制桶（按 IP 隔离）
    private final ConcurrentHashMap<String, Bucket> authBuckets = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, Bucket> apiBuckets = new ConcurrentHashMap<>();

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
        if (!enabled || "OPTIONS".equalsIgnoreCase(request.getMethod())) {
            return true;
        }

        String ip = getClientIp(request);
        String path = request.getRequestURI();

        // 认证接口严格限流：每分钟 5 次
        if (path.startsWith("/api/auth/") || path.startsWith("/api/face/login") || path.startsWith("/api/face/register")) {
            Bucket bucket = authBuckets.computeIfAbsent(ip, k -> Bucket.builder()
                    .addLimit(Bandwidth.builder()
                            .capacity(5)
                            .refillGreedy(5, Duration.ofMinutes(1))
                            .build())
                    .build());

            if (!bucket.tryConsume(1)) {
                response.setStatus(429);
                response.setContentType("application/json;charset=UTF-8");
                response.getWriter().write(JSON.toJSONString(Result.error(429, "请求过于频繁，请稍后再试")));
                return false;
            }
            return true;
        }

        // 通用 API 限流：每分钟 60 次
        if (path.startsWith("/api/")) {
            Bucket bucket = apiBuckets.computeIfAbsent(ip, k -> Bucket.builder()
                    .addLimit(Bandwidth.builder()
                            .capacity(60)
                            .refillGreedy(60, Duration.ofMinutes(1))
                            .build())
                    .build());

            if (!bucket.tryConsume(1)) {
                response.setStatus(429);
                response.setContentType("application/json;charset=UTF-8");
                response.getWriter().write(JSON.toJSONString(Result.error(429, "请求过于频繁，请稍后再试")));
                return false;
            }
        }

        return true;
    }

    private String getClientIp(HttpServletRequest request) {
        String xf = request.getHeader("X-Forwarded-For");
        if (xf != null && !xf.isEmpty()) {
            return xf.split(",")[0].trim();
        }
        String realIp = request.getHeader("X-Real-IP");
        if (realIp != null && !realIp.isEmpty()) {
            return realIp;
        }
        return request.getRemoteAddr();
    }
}
