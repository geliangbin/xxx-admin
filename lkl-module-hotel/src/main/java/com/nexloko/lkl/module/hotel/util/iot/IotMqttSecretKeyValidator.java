package com.nexloko.lkl.module.hotel.util.iot;

import cn.hutool.core.util.StrUtil;

import java.util.Base64;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * MQTT device_secret 数据库存储加密主密钥强校验工具。
 *
 * <p>目标：</p>
 * <ul>
 *     <li>开发、测试、生产环境都必须显式配置 {@code lkl.iot.mqtt.secret-key}</li>
 *     <li>禁止继续使用历史默认值</li>
 *     <li>推荐使用 {@code openssl rand -hex 32} 生成的 64 位 HEX 随机值</li>
 * </ul>
 */
public final class IotMqttSecretKeyValidator {

    public static final String PROPERTY_NAME = "lkl.iot.mqtt.secret-key";

    /**
     * 历史默认值，只允许用于识别并拒绝，不能再作为兜底密钥使用。
     */
    public static final String LEGACY_DEFAULT_SECRET_KEY = "nexloko-iot-mqtt-secret-key-2026";

    private static final Pattern HEX_256_BIT_OR_MORE = Pattern.compile("^[0-9a-fA-F]{64,}$");
    private static final Pattern BASE64_CHARS = Pattern.compile("^[A-Za-z0-9+/]+={0,2}$");
    private static final Pattern BASE64_URL_CHARS = Pattern.compile("^[A-Za-z0-9_-]+={0,2}$");

    private IotMqttSecretKeyValidator() {
    }

    /**
     * 校验并返回 trim 后的密钥。
     */
    public static String requireValid(String secretKey) {
        String key = StrUtil.trim(secretKey);

        if (StrUtil.isBlank(key)) {
            throw new IllegalArgumentException(PROPERTY_NAME + " 未配置。开发、测试、生产环境都必须显式配置强随机密钥");
        }

        if (LEGACY_DEFAULT_SECRET_KEY.equals(key)) {
            throw new IllegalArgumentException(PROPERTY_NAME + " 禁止使用历史默认值，请重新生成强随机密钥");
        }

        String lower = key.toLowerCase(Locale.ROOT);
        if (lower.contains("nexloko")
                || lower.contains("password")
                || lower.contains("secret-key")
                || lower.contains("secret_key")
                || lower.contains("test")
                || lower.contains("dev")
                || lower.contains("123456")) {
            throw new IllegalArgumentException(PROPERTY_NAME + " 包含明显弱口令片段，请使用强随机值");
        }

        if (key.length() < 32) {
            throw new IllegalArgumentException(PROPERTY_NAME + " 长度过短，至少需要 32 个字符，推荐 64 位 HEX");
        }

        if (isSameCharRepeated(key)) {
            throw new IllegalArgumentException(PROPERTY_NAME + " 不能由重复字符组成");
        }

        // 机器生成的 64 位 HEX 或 32 字节以上 Base64/Base64URL 直接认为满足强度要求。
        if (isStrongHexKey(key) || isStrongBase64Key(key)) {
            return key;
        }

        // 人工输入的非标准格式，需要更严格的复杂度和唯一字符数量。
        if (distinctCharCount(key) < 16) {
            throw new IllegalArgumentException(PROPERTY_NAME + " 随机性过低，唯一字符数量不足");
        }
        if (isStrongComplexKey(key)) {
            return key;
        }

        throw new IllegalArgumentException(PROPERTY_NAME
                + " 强度不足。推荐执行：openssl rand -hex 32，并将输出的 64 位 HEX 配置到该属性");
    }

    /**
     * 推荐格式：openssl rand -hex 32，生成 64 位 HEX，刚好 256 bit。
     */
    private static boolean isStrongHexKey(String key) {
        return key.length() % 2 == 0 && HEX_256_BIT_OR_MORE.matcher(key).matches();
    }

    /**
     * 兼容 Base64 / Base64URL，解码后至少 32 字节。
     */
    private static boolean isStrongBase64Key(String key) {
        if (BASE64_CHARS.matcher(key).matches()) {
            try {
                return Base64.getDecoder().decode(key).length >= 32;
            } catch (IllegalArgumentException ignored) {
                // try url decoder
            }
        }
        if (BASE64_URL_CHARS.matcher(key).matches()) {
            try {
                return Base64.getUrlDecoder().decode(key).length >= 32;
            } catch (IllegalArgumentException ignored) {
                return false;
            }
        }
        return false;
    }

    /**
     * 兼容人工输入的复杂密钥，但要求更长、字符类型更多。
     */
    private static boolean isStrongComplexKey(String key) {
        if (key.length() < 48) {
            return false;
        }
        boolean hasLower = false;
        boolean hasUpper = false;
        boolean hasDigit = false;
        boolean hasSpecial = false;
        for (char c : key.toCharArray()) {
            if (Character.isLowerCase(c)) {
                hasLower = true;
            } else if (Character.isUpperCase(c)) {
                hasUpper = true;
            } else if (Character.isDigit(c)) {
                hasDigit = true;
            } else {
                hasSpecial = true;
            }
        }
        return hasLower && hasUpper && hasDigit && hasSpecial && distinctCharCount(key) >= 20;
    }

    private static boolean isSameCharRepeated(String key) {
        if (key.length() <= 1) {
            return true;
        }
        char first = key.charAt(0);
        for (int i = 1; i < key.length(); i++) {
            if (key.charAt(i) != first) {
                return false;
            }
        }
        return true;
    }

    private static long distinctCharCount(String key) {
        return key.chars().distinct().count();
    }
}
