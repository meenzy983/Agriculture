package com.greenhouse.common.util;

import com.auth0.jwt.JWT;
import com.auth0.jwt.algorithms.Algorithm;
import com.auth0.jwt.interfaces.DecodedJWT;
import lombok.extern.slf4j.Slf4j;

import java.util.Date;

@Slf4j
public class JwtUtils {

    private static final String SECRET_KEY = resolveSecretKey();
    private static final long EXPIRE_TIME = 12 * 60 * 60 * 1000;

    private static String resolveSecretKey() {
        String key = System.getenv("JWT_SECRET_KEY");
        if (key == null || key.isBlank()) {
            String errorMsg = "========================================================\n" +
                    "!! SECURITY ALERT: JWT_SECRET_KEY environment variable is not set.\n" +
                    "!! The server will start, but JWT tokens will use an auto-generated\n" +
                    "!! random key that changes on every restart — all existing tokens\n" +
                    "!! will be invalidated.\n" +
                    "!! Set JWT_SECRET_KEY in your .env file for production use.\n" +
                    "========================================================";
            log.error(errorMsg);
            // Generate a random key so tokens don't survive restarts,
            // forcing the operator to notice and set the env var.
            key = java.util.UUID.randomUUID().toString() + java.util.UUID.randomUUID().toString();
            log.warn("Using temporary random JWT key (tokens will NOT survive restart)");
        }
        return key;
    }

    /**
     * 1. 颁发 Token (登录成功时调用)
     * 支持人脸登录和账号登录两种方式
     */
    public static String createToken(String username, Long userId, String faceId) {
        try {
            Date date = new Date(System.currentTimeMillis() + EXPIRE_TIME);
            Algorithm algorithm = Algorithm.HMAC256(SECRET_KEY);

            return JWT.create()
                    .withClaim("username", username)
                    .withClaim("userId", userId)
                    .withClaim("faceId", faceId)
                    .withExpiresAt(date)
                    .sign(algorithm);
        } catch (Exception e) {
            log.error("生成 JWT Token 失败", e);
            return null;
        }
    }

    /** 兼容旧接口 */
    public static String createToken(String username, String faceId) {
        return createToken(username, null, faceId);
    }

    /**
     * 2. 校验 Token (以后前端请求接口时，用来验证身份)
     * 返回解析后的用户名，如果校验失败返回 null
     */
    public static String verifyToken(String token) {
        try {
            Algorithm algorithm = Algorithm.HMAC256(SECRET_KEY);
            DecodedJWT jwt = JWT.require(algorithm).build().verify(token);
            return jwt.getClaim("username").asString();
        } catch (Exception e) {
            log.warn("Token 校验失败: 可能是伪造或已过期");
            return null;
        }
    }
    /**
     * 3. 解析 Token 中的 FaceId
     */
    public static String getFaceId(String token) {
        try {
            Algorithm algorithm = Algorithm.HMAC256(SECRET_KEY);
            DecodedJWT jwt = JWT.require(algorithm).build().verify(token);
            return jwt.getClaim("faceId").asString();
        } catch (Exception e) {
            return null;
        }
    }

    /**
     * 4. 解析 Token 中的 userId
     */
    public static Long getUserId(String token) {
        try {
            Algorithm algorithm = Algorithm.HMAC256(SECRET_KEY);
            DecodedJWT jwt = JWT.require(algorithm).build().verify(token);
            return jwt.getClaim("userId").asLong();
        } catch (Exception e) {
            return null;
        }
    }
}