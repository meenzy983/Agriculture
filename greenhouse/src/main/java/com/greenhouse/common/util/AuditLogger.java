package com.greenhouse.common.util;

import lombok.extern.slf4j.Slf4j;

/**
 * 统一审计日志工具。所有关键操作通过此工具记录，格式统一为：
 * AUDIT | <操作类型> | user= | ip= | 其他上下文...
 */
@Slf4j
public final class AuditLogger {

    private AuditLogger() {
        // utility class
    }

    /**
     * 记录登录尝试。
     * @param username 用户名
     * @param ip 客户端 IP
     * @param success 是否成功
     * @param reason 失败原因（成功时为 "OK"）
     */
    public static void logLoginAttempt(String username, String ip, boolean success, String reason) {
        log.info("AUDIT | LOGIN | user={} | ip={} | result={} | reason={}",
                username, ip, success ? "SUCCESS" : "FAILURE", reason);
    }

    /**
     * 记录设备控制操作。
     * @param username 操作人
     * @param greenhouseId 大棚 ID
     * @param device 设备名
     * @param action 动作 (ON/OFF)
     */
    public static void logDeviceControl(String username, String greenhouseId,
                                        String device, String action) {
        log.info("AUDIT | DEVICE_CONTROL | user={} | greenhouse={} | device={} | action={}",
                username, greenhouseId, device, action);
    }

    /**
     * 记录规则变更（阈值/联动/定时）。
     * @param username 操作人
     * @param ruleType 规则类型 (threshold / linkage / timer)
     * @param ruleId 规则 ID
     * @param operation 操作 (CREATE / UPDATE / DELETE)
     */
    public static void logRuleChange(String username, String ruleType,
                                      String ruleId, String operation) {
        log.info("AUDIT | RULE_CHANGE | user={} | type={} | ruleId={} | op={}",
                username, ruleType, ruleId, operation);
    }

    /**
     * 记录人脸认证结果。
     * @param username 用户名
     * @param faceId 人脸 ID
     * @param success 是否成功
     */
    public static void logFaceAuth(String username, String faceId, boolean success) {
        log.info("AUDIT | FACE_AUTH | user={} | faceId={} | result={}",
                username, faceId, success ? "SUCCESS" : "FAILURE");
    }
}
