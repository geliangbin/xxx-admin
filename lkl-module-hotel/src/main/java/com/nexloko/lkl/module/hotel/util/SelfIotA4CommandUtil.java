package com.nexloko.lkl.module.hotel.util;

import java.time.Instant;

/**
 * 自有后台复用当前项目已验证的 10B A4 干接点开门帧。
 * 格式：A4 + messageId(3B) + validUtc(4B) + functionMode(1B) + checksum(1B)
 * functionMode：0D普通开门，0E应急开门。
 */
public final class SelfIotA4CommandUtil {
    private SelfIotA4CommandUtil() {}

    public static String build10ByteOpenCommand(int messageId, long validSeconds, String functionModeHex) {
        long validUtc = Instant.now().getEpochSecond() + Math.max(validSeconds, 1);
        String msg = leftPad(Integer.toHexString(messageId & 0xFFFFFF).toUpperCase(), 6);
        String utc = leftPad(Long.toHexString(validUtc & 0xFFFFFFFFL).toUpperCase(), 8);
        String mode = normalizeByte(functionModeHex);
        String body = "A4" + msg + utc + mode;
        return body + checksumXor(body);
    }

    private static String checksumXor(String hex) {
        int xor = 0;
        for (int i = 0; i < hex.length(); i += 2) {
            xor ^= Integer.parseInt(hex.substring(i, i + 2), 16);
        }
        return leftPad(Integer.toHexString(xor & 0xFF).toUpperCase(), 2);
    }

    private static String normalizeByte(String hex) {
        if (hex == null || hex.trim().isEmpty()) return "0D";
        String v = hex.trim().replace("0x", "").replace("0X", "").toUpperCase();
        if (v.length() == 1) return "0" + v;
        if (v.length() == 2) return v;
        throw new IllegalArgumentException("functionMode 必须是 1 字节 HEX");
    }

    private static String leftPad(String v, int len) {
        StringBuilder sb = new StringBuilder(v == null ? "" : v);
        while (sb.length() < len) sb.insert(0, '0');
        if (sb.length() > len) return sb.substring(sb.length() - len);
        return sb.toString();
    }
}
