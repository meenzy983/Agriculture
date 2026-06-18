package com.greenhouse.common.config;

import com.alibaba.fastjson2.JSON;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.greenhouse.common.result.Result;
import com.greenhouse.entity.FaceInfo;
import com.greenhouse.entity.SysUser;
import com.greenhouse.mapper.FaceInfoMapper;
import com.greenhouse.mapper.SysUserMapper;
import com.greenhouse.common.util.JwtUtils;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.servlet.HandlerInterceptor;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

@Slf4j
@Component
public class JwtInterceptor implements HandlerInterceptor {

    @Autowired
    private FaceInfoMapper faceInfoMapper;

    @Autowired
    private SysUserMapper sysUserMapper;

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
            returnErrorResponse(response, "请求未携带Token，请先登录");
            return false;
        }

        String username = JwtUtils.verifyToken(token);
        if (username == null) {
            returnErrorResponse(response, "Token无效或已过期，请重新登录");
            return false;
        }

        String faceId = JwtUtils.getFaceId(token);
        Long userId = JwtUtils.getUserId(token);

        if (faceId != null) {
            LambdaQueryWrapper<FaceInfo> queryWrapper = new LambdaQueryWrapper<>();
            queryWrapper.eq(FaceInfo::getFaceId, faceId);
            if (faceInfoMapper.selectCount(queryWrapper) == 0) {
                log.warn("用户 [{}] 的人脸已被注销", username);
                returnErrorResponse(response, "您的账号已被注销，Token已失效！");
                return false;
            }
        } else if (userId != null) {
            SysUser user = sysUserMapper.selectById(userId);
            if (user == null || user.getIsActive() != 1) {
                log.warn("用户 [{}] 不存在或已被禁用", username);
                returnErrorResponse(response, "您的账号已被禁用或删除！");
                return false;
            }
        }

        request.setAttribute("currentUsername", username);
        if (userId != null) {
            request.setAttribute("currentUserId", userId);
        }
        return true;
    }

    private void returnErrorResponse(HttpServletResponse response, String msg) throws Exception {
        response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
        response.setContentType("application/json;charset=UTF-8");
        Result<Object> errorResult = Result.error(401, msg);
        response.getWriter().write(JSON.toJSONString(errorResult));
    }

    private String getIpAddress(HttpServletRequest request) {
        String ip = request.getRemoteAddr();
        if (ip != null && ip.indexOf(",") != -1) {
            ip = ip.substring(0, ip.indexOf(",")).trim();
        }
        return ip;
    }
}
