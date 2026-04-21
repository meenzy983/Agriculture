package com.greenhouse.config; // 你的实际包名

import com.alibaba.fastjson2.JSON;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.greenhouse.common.result.Result; // 替换为你的 Result 包名
import com.greenhouse.entity.FaceInfo;
import com.greenhouse.mapper.FaceInfoMapper;
import com.greenhouse.util.JwtUtils;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.servlet.HandlerInterceptor;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

@Slf4j
@Component
public class JwtInterceptor implements HandlerInterceptor {

    // 💡 新增：把数据库 Mapper 注入给保安
    @Autowired
    private FaceInfoMapper faceInfoMapper;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
        if ("OPTIONS".equalsIgnoreCase(request.getMethod())) {
            return true;
        }

        String token = request.getHeader("token");
        if (!StringUtils.hasText(token)) {
            String authHeader = request.getHeader("Authorization");
            if (StringUtils.hasText(authHeader) && authHeader.startsWith("Bearer ")) {
                token = authHeader.substring(7);
            }
        }

        if (!StringUtils.hasText(token)) {
            returnErrorResponse(response, "请求未携带Token，请先刷脸登录");
            return false;
        }

        // 1. 校验 Token 自身的合法性和是否过期
        String username = JwtUtils.verifyToken(token);
        if (username == null) {
            returnErrorResponse(response, "Token无效或已过期，请重新登录");
            return false;
        }

        // ==========================================
        // 🚨 2. 核心防御：防止“已注销用户”拿着旧 Token 闯门
        // ==========================================
        String faceId = JwtUtils.getFaceId(token);
        if (faceId != null) {
            // 去 MySQL 里查一下，这个 faceId 到底还在不在？
            LambdaQueryWrapper<FaceInfo> queryWrapper = new LambdaQueryWrapper<>();
            queryWrapper.eq(FaceInfo::getFaceId, faceId);

            // 如果查出来的数量是 0，说明这个人刚刚被管理员删除了（或者自己注销了）
            if (faceInfoMapper.selectCount(queryWrapper) == 0) {
                log.warn("🚨 拦截到废弃 Token：用户 [{}] 已被注销系统，但仍尝试访问", username);
                returnErrorResponse(response, "您的账号已被注销或删除，Token已失效！");
                return false;
            }
        }

        // 3. 一切正常，放行
        request.setAttribute("currentUsername", username);
        return true;
    }

    private void returnErrorResponse(HttpServletResponse response, String msg) throws Exception {
        response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
        response.setContentType("application/json;charset=UTF-8");
        // 这里如果是你们自己封装的 R 或 Result，请自行替换
        Result<Object> errorResult = Result.error(401, msg);
        response.getWriter().write(JSON.toJSONString(errorResult));
    }
}