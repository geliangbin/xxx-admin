package com.nexloko.lkl.module.hotel.util.iot;

import static com.nexloko.lkl.module.hotel.exception.HotelExceptionSupport.exceptionWithCause;

import static com.nexloko.lkl.module.hotel.enums.HotelExceptionErrorCodeConstants.*;

import cn.hutool.core.util.StrUtil;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;

import static com.nexloko.lkl.framework.common.exception.util.ServiceExceptionUtil.exception;
import static com.nexloko.lkl.module.hotel.enums.IotMqttErrorCodeConstants.IOT_DEVICE_SECRET_DECRYPT_FAIL;
import static com.nexloko.lkl.module.hotel.enums.IotMqttErrorCodeConstants.IOT_DEVICE_SECRET_LOST;

/**
 * MQTT 设备密钥生成、Hash、加解密工具。
 */
public final class IotSecretUtils {

    private static final SecureRandom RANDOM = new SecureRandom();
    private static final String CIPHER_PREFIX = "AESGCM:v1:";
    private static final String TEST_PLAIN_PREFIX = "TEST_PLAIN_NOT_PROD:";
    private static final String PLAIN_PREFIX = "PLAIN:";
    private static final int GCM_IV_BYTES = 12;
    private static final int GCM_TAG_BITS = 128;

    private IotSecretUtils() {
    }

    /**
     * 生成 16 字节随机密钥，HEX 后为 32 位小写字符串。
     */
    public static String randomDeviceSecret() {
        return randomHexLower(16);
    }

    /**
     * 生成 16 字节随机盐，HEX 后为 32 位小写字符串。
     */
    public static String randomSalt() {
        return randomHexLower(16);
    }

    public static String randomHexLower(int byteLength) {
        byte[] bytes = new byte[byteLength];
        RANDOM.nextBytes(bytes);
        return HexFormat.of().formatHex(bytes).toLowerCase();
    }

    public static String sha256HexLower(String text) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] result = digest.digest(text.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(result).toLowerCase();
        } catch (Exception e) {
            throw exceptionWithCause(HOTEL_IOT_SECRET_UTILS_091, e);
        }
    }

    public static String mask(String secret) {
        if (StrUtil.isBlank(secret) || secret.length() <= 8) {
            return "****";
        }
        return secret.substring(0, 4) + "****" + secret.substring(secret.length() - 4);
    }

    /**
     * EMQX 配置 sha256 + suffix 时，对应数据库 password_hash = SHA256(device_secret + salt)。
     */
    public static String buildPasswordHash(String deviceSecret, String salt) {
        return sha256HexLower(deviceSecret + salt);
    }

    public static String buildCredentialHash(String productKey, String deviceMac, String deviceSecret,
                                             String clientId, String username, Integer secretVersion) {
        int version = secretVersion == null ? 1 : secretVersion;
        return sha256HexLower(productKey + ":" + deviceMac + ":" + deviceSecret + ":" + clientId + ":" + username + ":" + version);
    }

    /**
     * 加密保存 device_secret。密钥来自配置 lkl.iot.mqtt.secret-key。
     *
     * <p>这里不再提供任何默认主密钥兜底；调用方必须传入已通过强校验的主密钥。</p>
     */
    public static String encryptDeviceSecret(String deviceSecret, String masterSecret) {
        if (StrUtil.isBlank(deviceSecret)) {
            throw exception(IOT_DEVICE_SECRET_LOST);
        }
        try {
            byte[] key = deriveAesKey(masterSecret);
            byte[] iv = new byte[GCM_IV_BYTES];
            RANDOM.nextBytes(iv);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, new SecretKeySpec(key, "AES"), new GCMParameterSpec(GCM_TAG_BITS, iv));
            byte[] encrypted = cipher.doFinal(deviceSecret.getBytes(StandardCharsets.UTF_8));
            return CIPHER_PREFIX
                    + Base64.getUrlEncoder().withoutPadding().encodeToString(iv)
                    + ":"
                    + Base64.getUrlEncoder().withoutPadding().encodeToString(encrypted);
        } catch (Exception e) {
            throw exceptionWithCause(HOTEL_IOT_SECRET_UTILS_092, e);
        }
    }

    /**
     * 解密 device_secret。
     *
     * <p>注意：即使兼容历史测试前缀，也会先校验 masterSecret，保证所有环境都必须配置强随机主密钥。</p>
     */
    public static String decryptDeviceSecret(String cipherText, String masterSecret) {
        if (StrUtil.isBlank(cipherText)) {
            throw exception(IOT_DEVICE_SECRET_LOST);
        }
        // 先校验主密钥，禁止因为历史测试前缀绕过强校验。
        IotMqttSecretKeyValidator.requireValid(masterSecret);
        if (cipherText.startsWith(TEST_PLAIN_PREFIX)) {
            return cipherText.substring(TEST_PLAIN_PREFIX.length());
        }
        if (cipherText.startsWith(PLAIN_PREFIX)) {
            return cipherText.substring(PLAIN_PREFIX.length());
        }
        if (!cipherText.startsWith(CIPHER_PREFIX)) {
            throw exception(IOT_DEVICE_SECRET_DECRYPT_FAIL);
        }
        try {
            String body = cipherText.substring(CIPHER_PREFIX.length());
            String[] parts = body.split(":");
            if (parts.length != 2) {
                throw exception(IOT_DEVICE_SECRET_DECRYPT_FAIL);
            }
            byte[] iv = Base64.getUrlDecoder().decode(parts[0]);
            byte[] encrypted = Base64.getUrlDecoder().decode(parts[1]);
            byte[] key = deriveAesKey(masterSecret);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, new SecretKeySpec(key, "AES"), new GCMParameterSpec(GCM_TAG_BITS, iv));
            byte[] plain = cipher.doFinal(encrypted);
            return new String(plain, StandardCharsets.UTF_8);
        } catch (Exception e) {
            throw exception(IOT_DEVICE_SECRET_DECRYPT_FAIL);
        }
    }

    private static byte[] deriveAesKey(String masterSecret) throws Exception {
        String value = IotMqttSecretKeyValidator.requireValid(masterSecret);
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        return digest.digest(value.getBytes(StandardCharsets.UTF_8));
    }

}
