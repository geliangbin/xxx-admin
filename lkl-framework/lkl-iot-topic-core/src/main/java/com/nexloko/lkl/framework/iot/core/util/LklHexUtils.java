package com.nexloko.lkl.framework.iot.core.util;

import java.util.Locale;

/**
 * MQTT 二进制载荷与十六进制字符串互转工具。
 *
 * <p>LKL 网关业务 Payload 统一按 byte[] 透传；为了日志、Kafka、接口展示稳定，
 * 内部统一使用 HEX 字符串表达 byte[]，不再把二进制强行转成 UTF-8 文本。</p>
 */
public final class LklHexUtils {

    private static final char[] HEX = "0123456789ABCDEF".toCharArray();

    private LklHexUtils() {
    }

    /**
     * byte[] 转大写 HEX，不带空格。
     */
    public static String toHex(byte[] bytes) {
        if (bytes == null || bytes.length == 0) {
            return "";
        }
        char[] result = new char[bytes.length * 2];
        for (int i = 0; i < bytes.length; i++) {
            int value = bytes[i] & 0xFF;
            result[i * 2] = HEX[value >>> 4];
            result[i * 2 + 1] = HEX[value & 0x0F];
        }
        return new String(result);
    }

    /**
     * HEX 转 byte[]。支持带空格、冒号、横杠、0x 前缀的调试写法。
     */
    public static byte[] fromHex(String hex) {
        String normalized = normalize(hex);
        if (normalized.isEmpty()) {
            return new byte[0];
        }
        if ((normalized.length() & 1) == 1) {
            throw new IllegalArgumentException("HEX长度必须是偶数: " + hex);
        }
        byte[] result = new byte[normalized.length() / 2];
        for (int i = 0; i < normalized.length(); i += 2) {
            int high = Character.digit(normalized.charAt(i), 16);
            int low = Character.digit(normalized.charAt(i + 1), 16);
            if (high < 0 || low < 0) {
                throw new IllegalArgumentException("非法HEX字符: " + hex);
            }
            result[i / 2] = (byte) ((high << 4) + low);
        }
        return result;
    }

    /**
     * 判断一个字符串是否可以作为 HEX payload 解析。
     */
    public static boolean isHex(String text) {
        try {
            fromHex(text);
            return true;
        } catch (Exception ignored) {
            return false;
        }
    }

    /**
     * 日志中只打印前 maxChars 个 HEX 字符，避免大包刷屏。
     */
    public static String abbreviateHex(byte[] bytes, int maxChars) {
        String hex = toHex(bytes);
        if (maxChars <= 0 || hex.length() <= maxChars) {
            return hex;
        }
        return hex.substring(0, maxChars) + "...";
    }

    private static String normalize(String hex) {
        if (hex == null) {
            return "";
        }
        return hex.trim()
                .replace("0x", "")
                .replace("0X", "")
                .replace(" ", "")
                .replace(":", "")
                .replace("-", "")
                .replace("_", "")
                .toUpperCase(Locale.ROOT);
    }
}
