package com.nexloko.lkl.module.hotel.util;

import org.springframework.dao.DuplicateKeyException;

import java.security.SecureRandom;
import java.util.Locale;

/**
 * 酒店基础数据唯一编码工具。
 *
 * <p>编码规则：</p>
 * <ul>
 *     <li>固定 6 位十进制数字，例如 {@code 004827}</li>
 *     <li>协议层按 BCD 编码时占 3 字节，每个字节保存 2 位十进制数字</li>
 *     <li>只负责生成候选值；最终唯一性必须由数据库唯一索引保证</li>
 * </ul>
 */
public final class HotelUniqueCodeUtils {

    /** 000001 ~ 999999，排除全零编码。 */
    private static final int CODE_MAX = 999_999;

    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private HotelUniqueCodeUtils() {
    }

    /**
     * 生成固定 6 位十进制编码。
     */
    public static String generateThreeByteDecimalCode() {
        return String.format(Locale.ROOT, "%06d", SECURE_RANDOM.nextInt(CODE_MAX) + 1);
    }

    /**
     * 判断 DuplicateKeyException 是否由指定唯一索引引起。
     *
     * <p>MySQL 驱动通常会在异常信息中返回：
     * {@code Duplicate entry 'xxxxxx' for key 'uk_xxx_code'}。</p>
     */
    public static boolean isDuplicateForIndex(DuplicateKeyException exception, String indexName) {
        if (exception == null || indexName == null || indexName.trim().isEmpty()) {
            return false;
        }

        String expected = indexName.toLowerCase(Locale.ROOT);
        Throwable current = exception;
        while (current != null) {
            String message = current.getMessage();
            if (message != null && message.toLowerCase(Locale.ROOT).contains(expected)) {
                return true;
            }
            current = current.getCause();
        }
        return false;
    }
}
