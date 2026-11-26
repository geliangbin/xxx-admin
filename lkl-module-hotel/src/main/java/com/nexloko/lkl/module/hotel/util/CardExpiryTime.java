package com.nexloko.lkl.module.hotel.util;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Locale;

/**
 * 发卡有效期以北京时间保存，A4 按 UTC 无符号 32 位秒数发送。
 */
public final class CardExpiryTime {

    private static final ZoneId CARD_ZONE = ZoneId.of("Asia/Shanghai");

    private CardExpiryTime() {
    }

    public static LocalDateTime now() {
        return LocalDateTime.now(CARD_ZONE);
    }

    public static String toHex(LocalDateTime time) {
        long seconds = time.atZone(CARD_ZONE).toEpochSecond();
        if (seconds < 0 || seconds > 0xFFFFFFFFL) {
            throw new IllegalArgumentException("卡片有效期超出 A4 时间范围");
        }
        return String.format(Locale.ROOT, "%08X", seconds);
    }

    public static LocalDateTime fromHex(String hex) {
        long seconds = Long.parseLong(hex, 16);
        return LocalDateTime.ofInstant(Instant.ofEpochSecond(seconds), CARD_ZONE);
    }
}
