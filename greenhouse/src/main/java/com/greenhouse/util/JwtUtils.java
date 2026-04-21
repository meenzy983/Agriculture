package com.greenhouse.util; // 换成你实际的包名

import com.auth0.jwt.JWT;
import com.auth0.jwt.algorithms.Algorithm;
import com.auth0.jwt.interfaces.DecodedJWT;
import lombok.extern.slf4j.Slf4j;

import java.util.Date;

@Slf4j
public class JwtUtils {

    // 💡 签名密钥（相当于你大棚系统的“玉玺”，千万不能泄露给前端）
    private static final String SECRET_KEY = "GreenHouse_Smart_Ai_Secret_Key_@2026";

    // 💡 Token 的有效时间，这里设置为 12 小时 (以毫秒为单位)
    private static final long EXPIRE_TIME = 12 * 60 * 60 * 1000;

    /**
     * 1. 颁发 Token (登录成功时调用)
     * 把用户名和人脸ID存进令牌里
     */
    public static String createToken(String username, String faceId) {
        try {
            Date date = new Date(System.currentTimeMillis() + EXPIRE_TIME);
            Algorithm algorithm = Algorithm.HMAC256(SECRET_KEY);

            return JWT.create()
                    // 将用户信息附带在 token 中
                    .withClaim("username", username)
                    .withClaim("faceId", faceId)
                    // Token 过期时间
                    .withExpiresAt(date)
                    // 签发 Token
                    .sign(algorithm);
        } catch (Exception e) {
            log.error("生成 JWT Token 失败", e);
            return null;
        }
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
}