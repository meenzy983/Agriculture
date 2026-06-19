package com.greenhouse.dashboard;

import jakarta.servlet.*;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.OutputStream;

/**
 * SPA 兜底过滤器：所有非 /api/、非静态资源的 GET 请求返回 index.html。
 * 解决 Vue Router 页面刷新 404 问题。
 */
@Component
@Order(Integer.MIN_VALUE + 10)
public class SpaFallbackFilter implements Filter {

    private static final String INDEX_PATH = System.getProperty("static.path", "/app/static") + "/index.html";

    @Override
    public void doFilter(ServletRequest req, ServletResponse res, FilterChain chain)
            throws IOException, ServletException {
        HttpServletRequest request = (HttpServletRequest) req;
        String path = request.getRequestURI();
        String method = request.getMethod();

        // 只处理 GET/HEAD，放行 API/WS/静态资源
        if (!"GET".equals(method) && !"HEAD".equals(method)) { chain.doFilter(req, res); return; }
        if (path.startsWith("/api/") || path.startsWith("/ws") ||
            path.startsWith("/swagger") || path.startsWith("/v3/")) {
            chain.doFilter(req, res);
            return;
        }
        // 已有后缀的是真实静态文件（.js/.css/.png 等）
        if (path.contains(".")) { chain.doFilter(req, res); return; }

        // SPA route → 返回 index.html（不可缓存，确保最新 JS 引用）
        File indexFile = new File(INDEX_PATH);
        if (indexFile.exists()) {
            res.setContentType("text/html;charset=UTF-8");
            jakarta.servlet.http.HttpServletResponse hsr = (jakarta.servlet.http.HttpServletResponse) res;
            hsr.setHeader("Cache-Control", "no-cache, no-store, must-revalidate");
            hsr.setHeader("Pragma", "no-cache");
            hsr.setHeader("Expires", "0");
            try (FileInputStream fis = new FileInputStream(indexFile);
                 OutputStream os = res.getOutputStream()) {
                byte[] buf = new byte[4096];
                int n;
                while ((n = fis.read(buf)) != -1) os.write(buf, 0, n);
            }
        } else {
            chain.doFilter(req, res);
        }
    }
}
