package com.greenhouse.service.impl;
import com.greenhouse.service.CaptchaService;

import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.concurrent.TimeUnit;

/**
 * 图形验证码服务。生成带干扰的 4 位字符图片，答案存 Redis (5min TTL)。
 */
@Slf4j
@Service
public class CaptchaServiceImpl implements CaptchaService {

    private final RedisTemplate<String, Object> redis;
    private final SecureRandom rnd = new SecureRandom();
    private static final String PREFIX = "captcha:";
    private static final long TTL_MINUTES = 5;
    private static final String CHARS = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final int W = 160, H = 56;

    public CaptchaServiceImpl(RedisTemplate<String, Object> redis) {
        this.redis = redis;
    }

    /** 生成验证码图片，返回 { captchaId, image: "data:image/png;base64,..." } */
    @Override
    public Result generate() {
        String code = randomCode(4);
        String id = randomId();
        BufferedImage img = drawImage(code);
        String base64 = toBase64(img);

        redis.opsForValue().set(PREFIX + id, code, TTL_MINUTES, TimeUnit.MINUTES);
        return new Result(id, "data:image/png;base64," + base64);
    }

    @Override
    public boolean verify(String captchaId, String answer) {
        if (captchaId == null || answer == null) return false;
        String key = PREFIX + captchaId;
        Object val = redis.opsForValue().get(key);
        if (val == null) return false;
        // FastJson2RedisSerializer 存 String 会带 JSON 引号，需去引号
        String expected = val.toString();
        if (expected.length() >= 2 && expected.startsWith("\"") && expected.endsWith("\"")) {
            expected = expected.substring(1, expected.length() - 1);
        }
        boolean ok = expected.equalsIgnoreCase(answer.trim());
        if (ok) redis.delete(key);
        return ok;
    }

    private String randomCode(int len) {
        StringBuilder sb = new StringBuilder(len);
        for (int i = 0; i < len; i++) sb.append(CHARS.charAt(rnd.nextInt(CHARS.length())));
        return sb.toString();
    }

    private String randomId() {
        return Long.toHexString(System.nanoTime()) + Integer.toHexString(rnd.nextInt(0xFFFF));
    }

    private BufferedImage drawImage(String code) {
        BufferedImage img = new BufferedImage(W, H, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

        // 背景网格渐变
        for (int y = 0; y < H; y++) {
            int c = 235 + rnd.nextInt(20);
            g.setColor(new Color(c, c, c));
            g.drawLine(0, y, W, y);
        }

        // 干扰点 - 大量
        for (int i = 0; i < 200; i++) {
            g.setColor(new Color(rnd.nextInt(200), rnd.nextInt(200), rnd.nextInt(200), 80 + rnd.nextInt(100)));
            g.fillOval(rnd.nextInt(W), rnd.nextInt(H), rnd.nextInt(4) + 1, rnd.nextInt(4) + 1);
        }

        // 干扰线 - 多条
        g.setStroke(new BasicStroke(2f));
        for (int i = 0; i < 6; i++) {
            g.setColor(new Color(100 + rnd.nextInt(120), 110 + rnd.nextInt(100), 130 + rnd.nextInt(90), 100 + rnd.nextInt(100)));
            g.drawLine(rnd.nextInt(W / 2), rnd.nextInt(H), W - rnd.nextInt(W / 2), rnd.nextInt(H));
        }

        // 细干扰线
        g.setStroke(new BasicStroke(1f));
        for (int i = 0; i < 8; i++) {
            g.setColor(new Color(rnd.nextInt(180), rnd.nextInt(180), rnd.nextInt(180), 80 + rnd.nextInt(100)));
            g.drawLine(rnd.nextInt(W), 0, rnd.nextInt(W), H);
        }

        // 字符：逐个绘制，旋转 + 偏移 + 变形
        String[] fontNames = {"Serif", "SansSerif", "Monospaced"};
        for (int i = 0; i < code.length(); i++) {
            char c = code.charAt(i);
            int fontSize = 30 + rnd.nextInt(10);
            Font font = new Font(fontNames[rnd.nextInt(3)], Font.BOLD + rnd.nextInt(2), fontSize);
            AffineTransform at = new AffineTransform();

            int x = 16 + i * 34 + rnd.nextInt(8);
            int y = 38 + rnd.nextInt(10);
            at.translate(x, y);
            double angle = (rnd.nextDouble() - 0.5) * 0.7; // ±0.35 rad — more rotation
            at.rotate(angle);
            // 轻微缩放变形
            double sx = 0.9 + rnd.nextDouble() * 0.3;
            double sy = 0.85 + rnd.nextDouble() * 0.3;
            at.scale(sx, sy);

            Font derived = font.deriveFont(at);
            g.setFont(derived);

            // 随机深色
            g.setColor(new Color(20 + rnd.nextInt(80), 30 + rnd.nextInt(80), 60 + rnd.nextInt(100)));
            g.drawString(String.valueOf(c), 0, 0);
        }

        // 最后加一层干扰弧线
        g.setStroke(new BasicStroke(1.2f));
        for (int i = 0; i < 3; i++) {
            g.setColor(new Color(rnd.nextInt(150), rnd.nextInt(150), rnd.nextInt(180), 60 + rnd.nextInt(80)));
            int ax = rnd.nextInt(W), ay = rnd.nextInt(H);
            g.drawArc(ax, ay, rnd.nextInt(60) + 20, rnd.nextInt(60) + 20, rnd.nextInt(360), rnd.nextInt(180) + 60);
        }

        g.dispose();
        return img;
    }

    private String toBase64(BufferedImage img) {
        try {
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            ImageIO.write(img, "png", bos);
            return Base64.getEncoder().encodeToString(bos.toByteArray());
        } catch (Exception e) {
            log.error("验证码图片编码失败", e);
            return "";
        }
    }

}
