package com.greenhouse.config;
import com.greenhouse.config.RateLimitInterceptor;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.io.PrintWriter;
import java.io.StringWriter;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * 速率限制拦截器纯单元测试。不启动 Spring 上下文，直接验证令牌桶行为。
 */
@DisplayName("速率限制拦截器")
class RateLimitInterceptorTest {

    private RateLimitInterceptor interceptor;
    private HttpServletRequest request;
    private HttpServletResponse response;

    @BeforeEach
    void setUp() throws Exception {
        interceptor = new RateLimitInterceptor();
        ReflectionTestUtils.setField(interceptor, "enabled", true);
        request = mock(HttpServletRequest.class);
        response = mock(HttpServletResponse.class);
        StringWriter writer = new StringWriter();
        when(response.getWriter()).thenReturn(new PrintWriter(writer));
    }

    @Nested
    @DisplayName("认证端点限流")
    class AuthEndpointTests {

        @Test @DisplayName("auth 端点第 6 次请求返回 429")
        void sixthAuthRequestReturns429() throws Exception {
            when(request.getMethod()).thenReturn("POST");
            when(request.getRemoteAddr()).thenReturn("192.168.1.100");
            when(request.getRequestURI()).thenReturn("/api/auth/login");

            // 前 5 次应该通过
            for (int i = 0; i < 5; i++) {
                assertThat(interceptor.preHandle(request, response, null))
                    .as("request %d should pass", i + 1)
                    .isTrue();
            }

            // 第 6 次应该被限制
            assertThat(interceptor.preHandle(request, response, null)).isFalse();
            verify(response, atLeastOnce()).setStatus(429);
        }

        @Test @DisplayName("face login 端点第 6 次返回 429")
        void sixthFaceLoginReturns429() throws Exception {
            when(request.getMethod()).thenReturn("POST");
            when(request.getRemoteAddr()).thenReturn("10.0.0.1");
            when(request.getRequestURI()).thenReturn("/api/face/login");

            for (int i = 0; i < 5; i++) {
                interceptor.preHandle(request, response, null);
            }

            assertThat(interceptor.preHandle(request, response, null)).isFalse();
        }
    }

    @Nested
    @DisplayName("通用 API 限流")
    class GeneralApiTests {

        @Test @DisplayName("通用 API 第 61 次请求返回 429")
        void sixtyFirstRequestReturns429() throws Exception {
            when(request.getMethod()).thenReturn("GET");
            when(request.getRemoteAddr()).thenReturn("10.0.0.50");
            when(request.getRequestURI()).thenReturn("/api/sensor/list");

            for (int i = 0; i < 60; i++) {
                assertThat(interceptor.preHandle(request, response, null))
                    .as("request %d should pass", i + 1)
                    .isTrue();
            }

            assertThat(interceptor.preHandle(request, response, null)).isFalse();
        }
    }

    @Nested
    @DisplayName("特殊路径处理")
    class SpecialPathTests {

        @Test @DisplayName("OPTIONS 请求始终放行")
        void optionsMethodAlwaysAllowed() throws Exception {
            when(request.getMethod()).thenReturn("OPTIONS");
            when(request.getRequestURI()).thenReturn("/api/auth/login");

            // OPTIONS 不做限流
            for (int i = 0; i < 100; i++) {
                assertThat(interceptor.preHandle(request, response, null)).isTrue();
            }
            verify(response, never()).setStatus(429);
        }

        @Test @DisplayName("/api/ 外部路径不限流")
        void nonApiPathNotRateLimited() throws Exception {
            when(request.getMethod()).thenReturn("GET");
            when(request.getRemoteAddr()).thenReturn("10.0.0.1");
            when(request.getRequestURI()).thenReturn("/static/app.js");

            for (int i = 0; i < 100; i++) {
                assertThat(interceptor.preHandle(request, response, null)).isTrue();
            }
        }
    }

    @Nested
    @DisplayName("IP 隔离")
    class IpIsolationTests {

        @Test @DisplayName("不同 IP 的令牌桶互相独立")
        void differentIpsHaveSeparateBuckets() throws Exception {
            HttpServletRequest requestB = mock(HttpServletRequest.class);
            when(requestB.getMethod()).thenReturn("POST");
            when(requestB.getRemoteAddr()).thenReturn("10.0.0.2");
            when(requestB.getRequestURI()).thenReturn("/api/auth/login");

            // IP-A 耗尽
            when(request.getMethod()).thenReturn("POST");
            when(request.getRemoteAddr()).thenReturn("10.0.0.1");
            when(request.getRequestURI()).thenReturn("/api/auth/login");
            for (int i = 0; i < 5; i++) {
                interceptor.preHandle(request, response, null);
            }
            assertThat(interceptor.preHandle(request, response, null)).isFalse(); // IP-A 已耗尽

            // IP-B 仍然可用
            assertThat(interceptor.preHandle(requestB, response, null)).isTrue();
        }
    }

    @Nested
    @DisplayName("X-Forwarded-For 代理 IP 提取")
    class ProxyIpTests {

        @Test @DisplayName("优先使用 X-Forwarded-For 头部")
        void prefersXForwardedFor() throws Exception {
            when(request.getMethod()).thenReturn("POST");
            when(request.getHeader("X-Forwarded-For")).thenReturn("1.2.3.4, 10.0.0.1");
            when(request.getRemoteAddr()).thenReturn("127.0.0.1");
            when(request.getRequestURI()).thenReturn("/api/auth/login");

            // IP "1.2.3.4" 的令牌桶，5 次后耗尽
            for (int i = 0; i < 5; i++) {
                assertThat(interceptor.preHandle(request, response, null)).isTrue();
            }
            assertThat(interceptor.preHandle(request, response, null)).isFalse();
        }

        @Test @DisplayName("X-Real-IP 作为备选")
        void fallsBackToXRealIp() throws Exception {
            when(request.getMethod()).thenReturn("POST");
            when(request.getHeader("X-Forwarded-For")).thenReturn(null);
            when(request.getHeader("X-Real-IP")).thenReturn("5.6.7.8");
            when(request.getRemoteAddr()).thenReturn("127.0.0.1");
            when(request.getRequestURI()).thenReturn("/api/auth/login");

            for (int i = 0; i < 5; i++) {
                assertThat(interceptor.preHandle(request, response, null)).isTrue();
            }
            assertThat(interceptor.preHandle(request, response, null)).isFalse();
        }
    }
}
