SET NAMES utf8mb4;
SET FOREIGN_KEY_CHECKS = 0;

-- ----------------------------
-- Table structure for device_bind
-- ----------------------------
CREATE TABLE IF NOT EXISTS `device_bind`  (
  `device_id` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '物理设备唯一标识',
  `greenhouse_id` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '绑定的所属大棚ID',
  `device_type` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '设备类型',
  `name` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '设备显示名称',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '绑定时间',
  PRIMARY KEY (`device_id`) USING BTREE,
  INDEX `idx_greenhouse_id`(`greenhouse_id` ASC) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '设备与大棚绑定关系表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Records of device_bind
-- ----------------------------
INSERT INTO `device_bind` (`device_id`, `greenhouse_id`, `device_type`, `name`) VALUES ('device', 'gh_01', 'sensor', '1号大棚温湿度计');

-- ----------------------------
-- Table structure for device_data
-- ----------------------------
CREATE TABLE IF NOT EXISTS `device_data`  (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `greenhouse_id` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT '' COMMENT '大棚唯一标识',
  `device_name` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL,
  `content` json NULL,
  `received_time` datetime NULL DEFAULT NULL,
  PRIMARY KEY (`id`) USING BTREE,
  INDEX `idx_device_name_time`(`device_name`, `received_time`) USING BTREE,
  INDEX `idx_greenhouse_time`(`greenhouse_id`, `received_time`) USING BTREE,
  INDEX `idx_received_time`(`received_time`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_unicode_ci AUTO_INCREMENT = 1 ROW_FORMAT = Dynamic;

-- ----------------------------
-- Records of device_data
-- ----------------------------

-- ----------------------------
-- Table structure for face_info
-- ----------------------------
CREATE TABLE IF NOT EXISTS `face_info`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `face_id` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT 'AI引擎生成的人脸唯一标识',
  `username` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '用户姓名/账号',
  `age` int NULL DEFAULT NULL COMMENT '年龄',
  `feature` mediumblob NULL COMMENT '人脸特征向量(二进制流)',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '注册时间',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_face_id`(`face_id` ASC) USING BTREE COMMENT 'face_id必须唯一'
) ENGINE = InnoDB AUTO_INCREMENT = 16 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '大棚系统_人脸注册信息表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Records of face_info
-- ----------------------------
INSERT INTO `face_info` VALUES (10, '2161f7d6e9da45eb81193e9a373929c9', '富', 21, NULL, '2026-04-22 08:01:46');
INSERT INTO `face_info` VALUES (11, 'dffc36b9cdfe41169c91157dff2bed0d', '1', NULL, NULL, '2026-04-22 08:06:36');
INSERT INTO `face_info` VALUES (12, '73e067fd3a474ffcb7e34df216f49fe6', '石', 20, NULL, '2026-04-22 08:16:55');
INSERT INTO `face_info` VALUES (13, '9cc073d8eb764ef08984ae14a2c314d5', 'sjii', 2, NULL, '2026-04-22 08:35:20');
INSERT INTO `face_info` VALUES (14, '68b98ab6187b48488463170a726bc270', 'dd', 12, NULL, '2026-04-22 08:35:47');
INSERT INTO `face_info` VALUES (15, '6dd8e8b2aba14899974af349caec63bd', '2', 21, NULL, '2026-04-23 03:05:04');
INSERT INTO `face_info` VALUES (16, '163f3a3083ac4d87845083c525b79fe6', '李', 520, NULL, '2026-04-23 07:11:09');

-- ----------------------------
-- Table structure for greenhouse
-- ----------------------------
CREATE TABLE IF NOT EXISTS `greenhouse`  (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `greenhouse_id` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '大棚唯一标识',
  `name` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL,
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE KEY `uk_greenhouse_id`(`greenhouse_id`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_unicode_ci ROW_FORMAT = Dynamic;

-- ----------------------------
-- Records of greenhouse
-- ----------------------------
INSERT INTO `greenhouse` VALUES (1, 'gh_01', '测试1');

-- ----------------------------
-- Table structure for limit_rules
-- ----------------------------
CREATE TABLE IF NOT EXISTS `limit_rules`  (
  `rule_id` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '规则唯一ID (主键)',
  `greenhouse_id` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '大棚唯一标识 (例如 gh_01)',
  `indicator` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '监控指标 (Temperature, Humidity, Luminance)',
  `min_value` decimal(10, 2) NULL DEFAULT NULL COMMENT '下限阈值，可为空',
  `max_value` decimal(10, 2) NULL DEFAULT NULL COMMENT '上限阈值，可为空',
  `enable` tinyint(1) NOT NULL DEFAULT 1 COMMENT '是否启用 (1:启用, 0:禁用)',
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`rule_id`) USING BTREE,
  INDEX `idx_greenhouse_indicator`(`greenhouse_id` ASC, `indicator` ASC) USING BTREE COMMENT '加速按大棚和指标查询规则'
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '阈值告警规则表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Records of limit_rules
-- ----------------------------
INSERT INTO `limit_rules` VALUES ('rule_humidity_0d942581', 'gg_01', 'Humidity', 40.00, 80.00, 0, '2026-04-23 14:46:30');
INSERT INTO `limit_rules` VALUES ('rule_temperature_17937c9d', 'gh_01', 'Temperature', 40.00, 80.00, 1, '2026-04-23 14:46:16');
INSERT INTO `limit_rules` VALUES ('rule_temperature_1d24ded9', 'gg_01', 'Temperature', 10.00, 30.00, 0, '2026-04-20 07:05:34');
INSERT INTO `limit_rules` VALUES ('rule_temperature_842fd7e1', 'gg_01', 'Temperature', 40.00, 80.00, 0, '2026-04-23 14:46:24');
INSERT INTO `limit_rules` VALUES ('rule_temperature_e7f7e57a', 'gg_01', 'Temperature', 40.00, 70.00, 0, '2026-04-20 07:05:34');

-- ----------------------------
-- Table structure for link_log
-- ----------------------------
CREATE TABLE IF NOT EXISTS `link_log`  (
  `log_id` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '日志ID (主键)',
  `linkage_id` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '关联的联动规则ID',
  `greenhouse_id` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '大棚唯一标识',
  `trigger_time` datetime NOT NULL COMMENT '规则触发时间',
  `trigger_conditions` varchar(512) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '触发时的条件快照说明 (如 \"温度>30 AND 湿度<40\")',
  `exec_action` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '执行的设备动作说明 (如 \"开启电机\")',
  `status` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '执行状态 (success, fail 等)',
  `error_msg` text CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL COMMENT '失败时的错误信息',
  PRIMARY KEY (`log_id`) USING BTREE,
  INDEX `idx_trigger_time`(`trigger_time` ASC) USING BTREE,
  INDEX `idx_greenhouse_time`(`greenhouse_id` ASC, `trigger_time` ASC) USING BTREE COMMENT '加速按大棚和时间段查询日志'
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '联动控制策略执行日志表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Records of link_log
-- ----------------------------
INSERT INTO `link_log` VALUES ('2046126154841894913', 'link_7d42eff2', 'gh_01', '2026-04-20 15:17:45', '{\"items\": [{\"value\": 30.0, \"operator\": \">\", \"indicator\": \"Temperature\"}, {\"value\": 40.0, \"operator\": \"<\", \"indicator\": \"Humidity\"}], \"logic\": \"AND\"}', '[{\"action\": true, \"device\": \"Motor\"}]', 'success', NULL);
INSERT INTO `link_log` VALUES ('2046506967983030274', 'link_7d42eff2', 'gh_01', '2026-04-21 16:30:58', '{\"items\": [{\"value\": 15, \"operator\": \">\", \"indicator\": \"Temperature\"}, {\"value\": 100, \"operator\": \"<\", \"indicator\": \"Humidity\"}], \"logic\": \"AND\"}', '[{\"action\": true, \"device\": \"Light\"}]', 'success', NULL);
INSERT INTO `link_log` VALUES ('2046506980255563778', 'link_7d42eff2', 'gh_01', '2026-04-21 16:31:01', '{\"items\": [{\"value\": 15, \"operator\": \">\", \"indicator\": \"Temperature\"}, {\"value\": 100, \"operator\": \"<\", \"indicator\": \"Humidity\"}], \"logic\": \"AND\"}', '[{\"action\": true, \"device\": \"Light\"}]', 'success', NULL);
INSERT INTO `link_log` VALUES ('2046507101026353153', 'link_7d42eff2', 'gh_01', '2026-04-21 16:31:30', '{\"items\": [{\"value\": 15, \"operator\": \">\", \"indicator\": \"Temperature\"}, {\"value\": 100, \"operator\": \"<\", \"indicator\": \"Humidity\"}], \"logic\": \"AND\"}', '[{\"action\": true, \"device\": \"Light\"}]', 'success', NULL);
INSERT INTO `link_log` VALUES ('2046507186615320578', 'link_7d42eff2', 'gh_01', '2026-04-21 16:31:50', '{\"items\": [{\"value\": 15, \"operator\": \">\", \"indicator\": \"Temperature\"}, {\"value\": 100, \"operator\": \"<\", \"indicator\": \"Humidity\"}], \"logic\": \"AND\"}', '[{\"action\": true, \"device\": \"Light\"}]', 'success', NULL);
INSERT INTO `link_log` VALUES ('2046507193296846850', 'link_7d42eff2', 'gh_01', '2026-04-21 16:31:52', '{\"items\": [{\"value\": 15, \"operator\": \">\", \"indicator\": \"Temperature\"}, {\"value\": 100, \"operator\": \"<\", \"indicator\": \"Humidity\"}], \"logic\": \"AND\"}', '[{\"action\": true, \"device\": \"Light\"}]', 'success', NULL);
INSERT INTO `link_log` VALUES ('2046507222627614722', 'link_7d42eff2', 'gh_01', '2026-04-21 16:31:59', '{\"items\": [{\"value\": 15, \"operator\": \">\", \"indicator\": \"Temperature\"}, {\"value\": 100, \"operator\": \"<\", \"indicator\": \"Humidity\"}], \"logic\": \"AND\"}', '[{\"action\": true, \"device\": \"Light\"}]', 'success', NULL);
INSERT INTO `link_log` VALUES ('2046507243641077761', 'link_7d42eff2', 'gh_01', '2026-04-21 16:32:04', '{\"items\": [{\"value\": 15, \"operator\": \">\", \"indicator\": \"Temperature\"}, {\"value\": 100, \"operator\": \"<\", \"indicator\": \"Humidity\"}], \"logic\": \"AND\"}', '[{\"action\": true, \"device\": \"Light\"}]', 'success', NULL);
INSERT INTO `link_log` VALUES ('2046507244941312002', 'link_7d42eff2', 'gh_01', '2026-04-21 16:32:04', '{\"items\": [{\"value\": 15, \"operator\": \">\", \"indicator\": \"Temperature\"}, {\"value\": 100, \"operator\": \"<\", \"indicator\": \"Humidity\"}], \"logic\": \"AND\"}', '[{\"action\": true, \"device\": \"Light\"}]', 'success', NULL);
INSERT INTO `link_log` VALUES ('link_log_0bb043ee', 'link_5e74b7d9', 'gh_01', '2026-04-16 11:23:02', '{\"items\": [{\"value\": 35.0, \"operator\": \">\", \"indicator\": \"Temperature\"}, {\"value\": 10.0, \"operator\": \"<\", \"indicator\": \"Temperature\"}, {\"value\": 80.0, \"operator\": \">\", \"indicator\": \"Humidity\"}, {\"value\": 1000.0, \"operator\": \"<\", \"indicator\": \"Luminance\"}], \"logic\": \"OR\"}', '[{\"action\": true, \"device\": \"Motor\"}, {\"action\": true, \"device\": \"Light\"}]', 'success', '');
INSERT INTO `link_log` VALUES ('link_log_56561853', 'link_5e74b7d9', 'gh_01', '2026-04-16 11:22:01', '{\"items\": [{\"value\": 35.0, \"operator\": \">\", \"indicator\": \"Temperature\"}, {\"value\": 10.0, \"operator\": \"<\", \"indicator\": \"Temperature\"}, {\"value\": 80.0, \"operator\": \">\", \"indicator\": \"Humidity\"}, {\"value\": 1000.0, \"operator\": \"<\", \"indicator\": \"Luminance\"}], \"logic\": \"OR\"}', '[{\"action\": true, \"device\": \"Motor\"}, {\"action\": true, \"device\": \"Light\"}]', 'success', '');
INSERT INTO `link_log` VALUES ('link_log_7ca93ede', 'link_5e74b7d9', 'gh_01', '2026-04-16 11:21:02', '{\"items\": [{\"value\": 35.0, \"operator\": \">\", \"indicator\": \"Temperature\"}, {\"value\": 10.0, \"operator\": \"<\", \"indicator\": \"Temperature\"}, {\"value\": 80.0, \"operator\": \">\", \"indicator\": \"Humidity\"}, {\"value\": 1000.0, \"operator\": \"<\", \"indicator\": \"Luminance\"}], \"logic\": \"OR\"}', '[{\"action\": true, \"device\": \"Motor\"}, {\"action\": true, \"device\": \"Light\"}]', 'success', '');
INSERT INTO `link_log` VALUES ('link_log_8571b8f4', 'link_5e74b7d9', 'gh_01', '2026-04-16 11:22:32', '{\"items\": [{\"value\": 35.0, \"operator\": \">\", \"indicator\": \"Temperature\"}, {\"value\": 10.0, \"operator\": \"<\", \"indicator\": \"Temperature\"}, {\"value\": 80.0, \"operator\": \">\", \"indicator\": \"Humidity\"}, {\"value\": 1000.0, \"operator\": \"<\", \"indicator\": \"Luminance\"}], \"logic\": \"OR\"}', '[{\"action\": true, \"device\": \"Motor\"}, {\"action\": true, \"device\": \"Light\"}]', 'success', '');
INSERT INTO `link_log` VALUES ('link_log_e5933b1e', 'link_5e74b7d9', 'gh_01', '2026-04-16 11:21:31', '{\"items\": [{\"value\": 35.0, \"operator\": \">\", \"indicator\": \"Temperature\"}, {\"value\": 10.0, \"operator\": \"<\", \"indicator\": \"Temperature\"}, {\"value\": 80.0, \"operator\": \">\", \"indicator\": \"Humidity\"}, {\"value\": 1000.0, \"operator\": \"<\", \"indicator\": \"Luminance\"}], \"logic\": \"OR\"}', '[{\"action\": true, \"device\": \"Motor\"}, {\"action\": true, \"device\": \"Light\"}]', 'success', '');

-- ----------------------------
-- Table structure for link_rules
-- ----------------------------
CREATE TABLE IF NOT EXISTS `link_rules`  (
  `linkage_id` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '联动规则ID (主键)',
  `greenhouse_id` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '大棚唯一标识',
  `condition_data` json NOT NULL COMMENT '触发条件 (存储 JSON 格式：AND/OR 及各项指标阈值)',
  `actions_data` json NOT NULL COMMENT '执行动作列表 (存储 JSON 格式的设备控制数组)',
  `enable` tinyint(1) NOT NULL DEFAULT 1 COMMENT '是否启用 (1:启用, 0:禁用)',
  `description` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '规则描述',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`linkage_id`) USING BTREE,
  INDEX `idx_greenhouse_enable`(`greenhouse_id` ASC, `enable` ASC) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '联动控制策略规则表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Records of link_rules
-- ----------------------------
INSERT INTO `link_rules` VALUES ('link_71a268d7', 'gg_01', '{\"items\": [{\"value\": 35.0, \"operator\": \">\", \"indicator\": \"Temperature\"}], \"logic\": \"OR\"}', '[{\"action\": true, \"device\": \"Motor\"}]', 0, '温度超35℃自动开启电机', '2026-04-16 14:21:36');
INSERT INTO `link_rules` VALUES ('link_7d42eff2', 'gh_01', '{\"items\": [{\"value\": 35, \"operator\": \">\", \"indicator\": \"Temperature\"}, {\"value\": 40, \"operator\": \"<\", \"indicator\": \"Humidity\"}], \"logic\": \"AND\"}', '[{\"action\": true, \"device\": \"Motor\"}]', 1, '温度>30℃且湿度<40%时开启大棚01电机', '2026-04-21 16:32:08');
INSERT INTO `link_rules` VALUES ('link_848abe4a', 'gg_01', '{\"items\": [{\"value\": 50, \"operator\": \"<\", \"indicator\": \"Temperature\"}, {\"value\": 100, \"operator\": \"<\", \"indicator\": \"Humidity\"}], \"logic\": \"OR\"}', '[{\"action\": true, \"device\": \"Light\"}]', 0, '开灯', '2026-04-23 14:46:47');

-- ----------------------------
-- Table structure for timer_rules
-- ----------------------------
CREATE TABLE IF NOT EXISTS `timer_rules`  (
  `timer_id` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '定时规则ID (主键)',
  `greenhouse_id` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '大棚唯一标识',
  `device` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '控制设备 (Motor, Light 等)',
  `action` tinyint(1) NOT NULL COMMENT '设备动作 (1:开启, 0:关闭)',
  `execute_time` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '执行时间 (ISO 8601 格式 或 Cron 表达式)',
  `enable` tinyint(1) NOT NULL DEFAULT 1 COMMENT '是否启用 (1:启用, 0:禁用)',
  `description` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '规则描述',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`timer_id`) USING BTREE,
  INDEX `idx_greenhouse_enable`(`greenhouse_id` ASC, `enable` ASC) USING BTREE COMMENT '加速筛选某大棚已启用的定时任务'
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '定时控制策略规则表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Records of timer_rules
-- ----------------------------
INSERT INTO `timer_rules` VALUES ('timer_aa00acfd', 'gh_01', 'Light', 1, '0 0 8 * * ?', 0, '每天早8点开灯', '2026-04-20 17:00:11');
INSERT INTO `timer_rules` VALUES ('timer_c7b63b7a', 'gg_01', 'Light', 1, '0 0 8 * * ?', 0, '每天早8点开灯', '2026-04-16 14:21:05');

-- ----------------------------
-- Table structure for warning
-- ----------------------------
CREATE TABLE IF NOT EXISTS `warning`  (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `time` datetime NULL DEFAULT NULL,
  `device_name` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL,
  `content` json NULL,
  PRIMARY KEY (`id`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_unicode_ci AUTO_INCREMENT = 1 ROW_FORMAT = Dynamic;

-- ----------------------------
-- Records of warning
-- ----------------------------

SET FOREIGN_KEY_CHECKS = 1;
