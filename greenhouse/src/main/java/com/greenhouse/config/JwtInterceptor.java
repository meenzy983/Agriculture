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

        // ==========================================
        // 🛡️ 新增：特权 IP 白名单放行逻辑
        // ==========================================
        String clientIp = getIpAddress(request);
        // 这里填入你想免密放行的 IP (比如你的硬件设备所在的 IP，或者本机 127.0.0.1)
        String whiteListIp = "192.168.20.31";

        if (whiteListIp.equals(clientIp) || "127.0.0.1".equals(clientIp) || "0:0:0:0:0:0:0:1".equals(clientIp)) {
            log.info("🔓 拦截器放行：检测到白名单特权 IP [{}]，跳过 Token 校验", clientIp);
            // 给白名单设备分配一个虚拟身份，防止后续业务逻辑中获取不到 currentUsername 报错
            request.setAttribute("currentUsername", "WhiteList_Device");
            return true; // 直接放行，后面的 Token 校验全都不执行了！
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
    /**
     * 💡 架构师级辅助方法：获取客户端真实 IP
     * 防止系统部署在 Nginx 等反向代理后面时，获取到的全是服务器本地 IP
     */
    private String getIpAddress(HttpServletRequest request) {
        String ip = request.getHeader("x-forwarded-for");
        if (ip == null || ip.length() == 0 || "unknown".equalsIgnoreCase(ip)) {
            ip = request.getHeader("Proxy-Client-IP");
        }
        if (ip == null || ip.length() == 0 || "unknown".equalsIgnoreCase(ip)) {
            ip = request.getHeader("WL-Proxy-Client-IP");
        }
        if (ip == null || ip.length() == 0 || "unknown".equalsIgnoreCase(ip)) {
            ip = request.getHeader("HTTP_CLIENT_IP");
        }
        if (ip == null || ip.length() == 0 || "unknown".equalsIgnoreCase(ip)) {
            ip = request.getHeader("HTTP_X_FORWARDED_FOR");
        }
        if (ip == null || ip.length() == 0 || "unknown".equalsIgnoreCase(ip)) {
            ip = request.getRemoteAddr();
        }
        // 如果是多级代理，取第一个 IP 为客户端真实 IP
        if (ip != null && ip.indexOf(",") != -1) {
            ip = ip.substring(0, ip.indexOf(",")).trim();
        }
        return ip;
    }
}