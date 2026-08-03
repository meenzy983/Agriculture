package com.greenhouse.service.impl;
import com.greenhouse.service.CacheService;

import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.Optional;

/**
 * 缓存服务：封装 Redis 操作，主要用于缓存大棚列表和传感器最新数据。
 * 缓存 TTL 短（10秒），保证数据新鲜度同时减少数据库压力。
 */
@Service
public class CacheServiceImpl implements CacheService {

    private final RedisTemplate<String, Object> redis;

    private static final Duration OVERVIEW_TTL = Duration.ofSeconds(10);
    private static final Duration SENSOR_TTL = Duration.ofSeconds(5);

    public CacheServiceImpl(RedisTemplate<String, Object> redis) {
        this.redis = redis;
    }

    @Override
    public void put(String key, Object value, Duration ttl) {
        try {
            redis.opsForValue().set(key, value, ttl);
        } catch (Exception ignored) {}
    }

    @SuppressWarnings("unchecked")
    @Override
    public <T> Optional<T> get(String key) {
        try {
            Object val = redis.opsForValue().get(key);
            return Optional.ofNullable((T) val);
        } catch (Exception e) {
            return Optional.empty();
        }
    }

    @Override
    public void delete(String key) {
        try { redis.delete(key); } catch (Exception ignored) {}
    }

    // ---- 预定义缓存 key ----
    @Override
    public String overviewKey() { return "cache:overview"; }
    @Override
    public String sensorKey(String greenhouseId) { return "cache:sensor:" + greenhouseId; }

    @Override
    public Duration overviewTtl() { return OVERVIEW_TTL; }
    @Override
    public Duration sensorTtl() { return SENSOR_TTL; }
}
