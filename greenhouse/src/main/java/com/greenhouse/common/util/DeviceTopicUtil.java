package com.greenhouse.common.util;

import org.springframework.util.StringUtils;

public final class DeviceTopicUtil {
    private DeviceTopicUtil() {
    }

    public static String normalizeDeviceName(String greenhouseIdOrDeviceName) {
        if (!StringUtils.hasText(greenhouseIdOrDeviceName)) {
            return greenhouseIdOrDeviceName;
        }
        String value = greenhouseIdOrDeviceName.trim();
        if (value.toLowerCase().startsWith("device")) {
            return value.toLowerCase();
        }
        String digits = value.replaceAll("\\D+", "");
        if (!StringUtils.hasText(digits)) {
            return value.toLowerCase();
        }
        return "device" + Integer.parseInt(digits);
    }

    public static String extractDeviceNameFromDataTopic(String topic) {
        if (!StringUtils.hasText(topic)) {
            return null;
        }
        String[] parts = topic.split("/");
        // 支持 2 段 (device/data) 和 3 段 (greenhouse/device/data) 格式
        // 设备名始终是倒数第二段
        if (parts.length < 2 || !"data".equalsIgnoreCase(parts[parts.length - 1])) {
            return null;
        }
        return parts[parts.length - 2].toLowerCase();
    }

    public static String buildCommandTopic(String greenhouseIdOrDeviceName) {
        return "greenhouse/" + normalizeDeviceName(greenhouseIdOrDeviceName) + "/command";
    }

    public static boolean sameDevice(String left, String right) {
        if (!StringUtils.hasText(left) || !StringUtils.hasText(right)) {
            return false;
        }
        return normalizeDeviceName(left).equalsIgnoreCase(normalizeDeviceName(right));
    }
}
