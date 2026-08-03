package com.greenhouse.service;

import java.time.Duration;
import java.util.Optional;

public interface CacheService {

    void put(String key, Object value, Duration ttl);

    <T> Optional<T> get(String key);

    void delete(String key);

    String overviewKey();

    String sensorKey(String greenhouseId);

    Duration overviewTtl();

    Duration sensorTtl();
}
