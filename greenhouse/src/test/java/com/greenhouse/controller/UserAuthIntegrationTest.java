package com.greenhouse.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.nio.charset.StandardCharsets;
import java.util.Map;

import static org.assertj.core.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * 用户认证集成测试。
 * 使用 H2 内存数据库 + @SpringBootTest 完整启动 Spring 上下文。
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.MOCK)
@AutoConfigureMockMvc
@ActiveProfiles("test")
@DisplayName("用户认证集成测试")
class UserAuthIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;

    private static final String TEST_USERNAME = "testuser";
    private static final String TEST_EMAIL = "test@greenhouse.local";
    private static final String TEST_PASSWORD = "Test123456";

    @Nested
    @DisplayName("注册流程")
    class RegistrationTests {

        @Test @DisplayName("正常注册 → 返回 JWT token")
        void registerSuccessReturnsToken() throws Exception {
            Map<String, String> body = Map.of(
                "username", "regtest_user",
                "email", "regtest@gh.local",
                "password", TEST_PASSWORD,
                "nickname", "Test User"
            );

            String response = mockMvc.perform(post("/api/auth/register")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);

            var json = objectMapper.readValue(response, Map.class);
            assertThat(json.get("success"))
                    .as("registration response: %s", response)
                    .isEqualTo(true);
            assertThat(json.get("token")).isNotNull().asString().isNotEmpty();
            assertThat(json.get("username")).isEqualTo("regtest_user");
        }

        @Test @DisplayName("重复用户名 → 返回错误")
        void duplicateUsernameReturnsError() throws Exception {
            // 先注册第一个用户
            Map<String, String> body = Map.of(
                "username", "dupuser",
                "email", "dup1@test.local",
                "password", TEST_PASSWORD
            );
            mockMvc.perform(post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isOk());

            // 尝试用相同用户名再次注册
            Map<String, String> dupBody = Map.of(
                "username", "dupuser",
                "email", "dup2@test.local",
                "password", TEST_PASSWORD
            );
            String response = mockMvc.perform(post("/api/auth/register")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(dupBody)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);

            var json = objectMapper.readValue(response, Map.class);
            assertThat(json.get("success")).isEqualTo(false);
        }

        @Test @DisplayName("缺少必填字段 → 返回 400")
        void missingFieldsReturns400() throws Exception {
            Map<String, String> body = Map.of("username", "incomplete");

            mockMvc.perform(post("/api/auth/register")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(400));
        }
    }

    @Nested
    @DisplayName("登录流程")
    class LoginTests {

        private static final String LOGIN_USER = "logintest_user";

        @BeforeEach
        void registerUser() throws Exception {
            Map<String, String> body = Map.of(
                "username", LOGIN_USER,
                "email", "logintest@gh.local",
                "password", TEST_PASSWORD
            );
            mockMvc.perform(post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(body)));
        }

        @Test @DisplayName("正确密码登录 → 返回 JWT token")
        void loginSuccessReturnsToken() throws Exception {
            Map<String, String> loginBody = Map.of(
                "username", LOGIN_USER,
                "password", TEST_PASSWORD
            );

            String response = mockMvc.perform(post("/api/auth/login")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(loginBody)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);

            var json = objectMapper.readValue(response, Map.class);
            assertThat(json.get("success")).isEqualTo(true);
            assertThat(json.get("token")).isNotNull();
        }

        @Test @DisplayName("错误密码 → 返回错误")
        void wrongPasswordReturnsError() throws Exception {
            Map<String, String> loginBody = Map.of(
                "username", LOGIN_USER,
                "password", "WrongPassword999"
            );

            String response = mockMvc.perform(post("/api/auth/login")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(loginBody)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);

            var json = objectMapper.readValue(response, Map.class);
            assertThat(json.get("success")).isEqualTo(false);
            assertThat((String) json.get("message")).contains("密码错误");
        }

        @Test @DisplayName("不存在的用户 → 返回错误")
        void nonexistentUserReturnsError() throws Exception {
            Map<String, String> loginBody = Map.of(
                "username", "nobody_here",
                "password", TEST_PASSWORD
            );

            String response = mockMvc.perform(post("/api/auth/login")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(loginBody)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);

            var json = objectMapper.readValue(response, Map.class);
            assertThat(json.get("success")).isEqualTo(false);
            assertThat((String) json.get("message")).contains("不存在");
        }
    }

    @Nested
    @DisplayName("JWT 鉴权拦截")
    class JwtAuthTests {

        private String validToken;

        @BeforeEach
        void registerAndGetToken() throws Exception {
            Map<String, String> body = Map.of(
                "username", "authtest",
                "email", "authtest@gh.local",
                "password", TEST_PASSWORD
            );
            String response = mockMvc.perform(post("/api/auth/register")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
            var json = objectMapper.readValue(response, Map.class);
            validToken = (String) json.get("token");
        }

        @Test @DisplayName("无令牌访问受保护接口 → 401")
        void noTokenReturns401() throws Exception {
            mockMvc.perform(get("/api/sensor/list"))
                .andExpect(status().is(401));
        }

        @Test @DisplayName("有效令牌访问受保护接口 → 200")
        void validTokenReturns200() throws Exception {
            // 注意：受保护接口可能返回 200 即使没有数据，只要认证通过即可
            mockMvc.perform(get("/api/sensor/list")
                    .header("Authorization", "Bearer " + validToken))
                .andExpect(status().is(200));
        }

        @Test @DisplayName("伪造令牌 → 401")
        void fakeTokenReturns401() throws Exception {
            mockMvc.perform(get("/api/sensor/list")
                    .header("Authorization", "Bearer fake.invalid.token"))
                .andExpect(status().is(401));
        }
    }
}
