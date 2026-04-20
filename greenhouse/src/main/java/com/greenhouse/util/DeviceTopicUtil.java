package com.greenhouse.util;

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
        if (parts.length != 2 || !"data".equalsIgnoreCase(parts[1])) {
            return null;
        }
        return parts[0].toLowerCase();
    }

    public static String buildCommandTopic(String greenhouseIdOrDeviceName) {
        return normalizeDeviceName(greenhouseIdOrDeviceName) + "/command";
    }

    public static boolean sameDevice(String left, String right) {
        if (!StringUtils.hasText(left) || !StringUtils.hasText(right)) {
            return false;
        }
        return normalizeDeviceName(left).equalsIgnoreCase(normalizeDeviceName(right));
    }
}
