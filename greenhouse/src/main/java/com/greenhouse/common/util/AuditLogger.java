package com.greenhouse.common.util;

import com.greenhouse.entity.AuditLog;
import com.greenhouse.mapper.AuditLogMapper;
import lombok.extern.slf4j.Slf4j;

import java.time.LocalDateTime;

/**
 * 统一审计日志工具。所有关键操作通过此工具记录，同时写入日志文件和数据库。
 */
@Slf4j
public final class AuditLogger {

    private AuditLogger() {}

    private static AuditLogMapper auditLogMapper;

    public static void setMapper(AuditLogMapper mapper) {
        auditLogMapper = mapper;
    }

    private static void save(String type, String username, String ip, String detail, String result) {
        // 日志文件
        log.info("AUDIT | {} | user={} | ip={} | detail={} | result={}", type, username, ip, detail, result);
        // 数据库
        if (auditLogMapper != null) {
            try {
                AuditLog al = new AuditLog();
                al.setType(type);
                al.setUsername(username);
                al.setIp(ip);
                al.setDetail(detail != null && detail.length() > 500 ? detail.substring(0, 500) : detail);
                al.setResult(result);
                al.setCreateTime(LocalDateTime.now());
                auditLogMapper.insert(al);
            } catch (Exception e) {
                log.warn("审计日志写入数据库失败: {}", e.getMessage());
            }
        }
    }

    public static void logLoginAttempt(String username, String ip, boolean success, String reason) {
        save("LOGIN", username, ip, reason, success ? "SUCCESS" : "FAILURE");
    }

    public static void logDeviceControl(String username, String greenhouseId, String device, String action) {
        save("DEVICE_CONTROL", username, null, "greenhouse=" + greenhouseId + " device=" + device + " action=" + action, action);
    }

    public static void logRuleChange(String username, String ruleType, String ruleId, String operation) {
        save("RULE_CHANGE", username, null, "type=" + ruleType + " ruleId=" + ruleId + " op=" + operation, operation);
    }

    public static void logFaceAuth(String username, String faceId, boolean success) {
        save("FACE_AUTH", username, null, "faceId=" + faceId, success ? "SUCCESS" : "FAILURE");
    }
}
