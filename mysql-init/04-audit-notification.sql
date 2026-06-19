-- 04-audit-notification.sql
-- 审计日志表、通知配置表，以及 warning 表字段补全（幂等）

-- 1. 审计日志表
CREATE TABLE IF NOT EXISTS `audit_log` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `type` VARCHAR(50) DEFAULT NULL COMMENT '操作类型: login/operation/system',
  `username` VARCHAR(100) DEFAULT NULL COMMENT '操作用户',
  `ip` VARCHAR(50) DEFAULT NULL COMMENT '操作IP',
  `detail` TEXT DEFAULT NULL COMMENT '操作详情',
  `result` VARCHAR(20) DEFAULT NULL COMMENT '操作结果: success/failure',
  `create_time` DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '操作时间',
  PRIMARY KEY (`id`),
  KEY `idx_audit_type` (`type`),
  KEY `idx_audit_username` (`username`),
  KEY `idx_audit_create_time` (`create_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='审计日志表';

-- 2. 通知配置表
CREATE TABLE IF NOT EXISTS `notification_config` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `user_id` BIGINT NOT NULL COMMENT '用户ID',
  `type` VARCHAR(20) NOT NULL COMMENT '通知类型: email/webhook',
  `target` VARCHAR(500) NOT NULL COMMENT '通知目标: 邮箱地址或Webhook URL',
  `enable` TINYINT(1) DEFAULT 1 COMMENT '是否启用',
  `create_time` DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  KEY `idx_notification_user_id` (`user_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='通知配置表';

-- 3. warning 表字段补全（幂等：仅在列不存在时添加）
SET @col_status = (SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS
  WHERE TABLE_SCHEMA = 'greenhouse_db' AND TABLE_NAME = 'warning' AND COLUMN_NAME = 'status');
SET @sql1 = IF(@col_status = 0,
  'ALTER TABLE `warning` ADD COLUMN `status` VARCHAR(20) DEFAULT ''active'' COMMENT ''告警状态: active/acknowledged/resolved''',
  'SELECT ''Column status already exists'' AS msg');
PREPARE stmt FROM @sql1; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_rt = (SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS
  WHERE TABLE_SCHEMA = 'greenhouse_db' AND TABLE_NAME = 'warning' AND COLUMN_NAME = 'resolved_time');
SET @sql2 = IF(@col_rt = 0,
  'ALTER TABLE `warning` ADD COLUMN `resolved_time` DATETIME DEFAULT NULL COMMENT ''告警恢复时间''',
  'SELECT ''Column resolved_time already exists'' AS msg');
PREPARE stmt FROM @sql2; EXECUTE stmt; DEALLOCATE PREPARE stmt;
