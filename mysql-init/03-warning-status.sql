-- 告警表增加状态字段（幂等：仅在列不存在时添加）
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
