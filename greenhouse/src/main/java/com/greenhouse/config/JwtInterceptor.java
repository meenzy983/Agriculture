package com.greenhouse.config; // 替换为你实际的包名

import com.alibaba.fastjson2.JSON;
import com.greenhouse.common.result.Result;
import com.greenhouse.util.JwtUtils;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.servlet.HandlerInterceptor;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

@Slf4j
@Component
public class JwtInterceptor implements HandlerInterceptor {

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
        // 1. 放行前端跨域时发起的 OPTIONS 预检请求
        if ("OPTIONS".equalsIgnoreCase(request.getMethod())) {
            return true;
        }

        // 2. 从请求头 (Header) 中获取 token
        // 前端通常会放在 header 的 "token" 字段，或者标准的 "Authorization" 字段里
        String token = request.getHeader("token");
        if (!StringUtils.hasText(token)) {
            String authHeader = request.getHeader("Authorization");
            if (StringUtils.hasText(authHeader) && authHeader.startsWith("Bearer ")) {
                token = authHeader.substring(7); // 截掉 "Bearer " 前缀
            }
        }

        // 3. 如果没带 Token，直接打回
        if (!StringUtils.hasText(token)) {
            log.warn("🚨 拦截到非法请求，未携带 Token: {}", request.getRequestURI());
            returnErrorResponse(response, "请求未携带Token，请先刷脸登录");
            return false; // 返回 false 代表拦截，不让请求进入 Controller
        }

        // 4. 调用我们写好的 JwtUtils 校验 Token 的真伪和是否过期
        String username = JwtUtils.verifyToken(token);
        if (username == null) {
            log.warn("🚨 拦截到非法请求，Token 无效或已过期: {}", request.getRequestURI());
            returnErrorResponse(response, "Token无效或已过期，请重新刷脸登录");
            return false;
        }

        // 5. 校验通过，放行！(还可以把解析出来的用户名塞进 request 里，方便后续业务使用)
        request.setAttribute("currentUsername", username);
        return true;
    }

    /**
     * 辅助方法：给前端返回标准格式的 JSON 错误提示
     */
    private void returnErrorResponse(HttpServletResponse response, String msg) throws Exception {
        // 设置响应状态码为 401 Unauthorized (未授权)
        response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
        response.setContentType("application/json;charset=UTF-8");

        // 使用项目中统一的 Result 返回结构
        Result<Object> errorResult = Result.error(401, msg);
        response.getWriter().write(JSON.toJSONString(errorResult));
    }
}