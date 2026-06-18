-- ============================================================
-- TimescaleDB 初始化 — 传感器时序数据超表
-- ============================================================

CREATE TABLE IF NOT EXISTS sensor_data (
    time           TIMESTAMPTZ NOT NULL,
    greenhouse_id  VARCHAR(64) NOT NULL,
    device_id      VARCHAR(128) NOT NULL,
    temperature    DOUBLE PRECISION,
    humidity       DOUBLE PRECISION,
    light          DOUBLE PRECISION,
    soil_moisture  DOUBLE PRECISION,
    light_status   BOOLEAN,
    fan_status     BOOLEAN,
    pump_status    BOOLEAN,
    curtain_status BOOLEAN
);

-- 转换为超表（7天分区）
SELECT create_hypertable('sensor_data', 'time',
    chunk_time_interval => INTERVAL '1 day',
    if_not_exists => TRUE
);

-- 索引：按大棚 + 时间查询
CREATE INDEX IF NOT EXISTS idx_sensor_greenhouse_time
    ON sensor_data (greenhouse_id, time DESC);

-- 索引：按设备 + 时间查询
CREATE INDEX IF NOT EXISTS idx_sensor_device_time
    ON sensor_data (device_id, time DESC);

-- 压缩策略：7天后的数据自动压缩
ALTER TABLE sensor_data SET (
    timescaledb.compress,
    timescaledb.compress_segmentby = 'greenhouse_id',
    timescaledb.compress_orderby = 'time DESC, device_id'
);

SELECT add_compression_policy('sensor_data', INTERVAL '7 days',
    if_not_exists => TRUE
);

-- 保留策略：90天后的数据自动删除
SELECT add_retention_policy('sensor_data', INTERVAL '90 days',
    if_not_exists => TRUE
);
