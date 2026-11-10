package com.nexloko.lkl.module.hotel.util;

import static com.nexloko.lkl.framework.common.exception.util.ServiceExceptionUtil.exception;

import static com.nexloko.lkl.module.hotel.exception.HotelExceptionSupport.exceptionWithCause;

import static com.nexloko.lkl.module.hotel.enums.HotelExceptionErrorCodeConstants.*;

import cn.hutool.core.util.StrUtil;

import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Set;

/**
 * 门锁协议楼栋/楼层映射编号工具类。
 *
 * <p>统一约定：</p>
 * <ul>
 *     <li>h_build.bit_number 保存“楼栋协议角标”，只能是 01~08，不是真实楼栋 code。</li>
 *     <li>h_floor.bit_number 保存“楼层协议角标”，只能是 01~16，不是真实楼层号。</li>
 *     <li>A2-06 设置锁自身楼栋/楼层标识时使用 3B + 3B 的角标值，例如 1栋3楼：000001000003。</li>
 *     <li>A4 制楼栋卡/楼层卡时使用 bit mask：楼栋 1B、楼层 2B。</li>
 * </ul>
 */
public final class ProtocolBitNumberUtils {

    public static final int MAX_BUILD_BIT_NUMBER = 8;
    public static final int MAX_FLOOR_BIT_NUMBER = 16;

    private ProtocolBitNumberUtils() {
    }

    /**
     * 规范化协议角标。空值返回 null；非数字或越界抛 IllegalArgumentException。
     */
    public static String normalizeOrdinal(String raw, int max) {
        if (StrUtil.isBlank(raw)) {
            return null;
        }
        int value = parseRequiredOrdinal(raw, max);
        return String.format(Locale.ROOT, "%02d", value);
    }

    /**
     * 解析协议角标。空值返回 null；非数字或越界抛 IllegalArgumentException。
     */
    public static Integer parseOrdinal(String raw, int max) {
        if (StrUtil.isBlank(raw)) {
            return null;
        }
        return parseRequiredOrdinal(raw, max);
    }

    /**
     * 解析必填协议角标。
     */
    public static int parseRequiredOrdinal(String raw, int max) {
        if (StrUtil.isBlank(raw)) {
            throw exception(HOTEL_PROTOCOL_BIT_NUMBER_UTILS_013);
        }
        String text = StrUtil.trim(raw).replace("0x", "").replace("0X", "");
        if (!text.matches("\\d+")) {
            throw exception(HOTEL_PROTOCOL_BIT_NUMBER_UTILS_014);
        }
        int value;
        try {
            value = Integer.parseInt(text);
        } catch (NumberFormatException ex) {
            throw exceptionWithCause(HOTEL_PROTOCOL_BIT_NUMBER_UTILS_015, ex);
        }
        if (value < 1 || value > max) {
            throw exception(HOTEL_PROTOCOL_BIT_NUMBER_UTILS_016, max);
        }
        return value;
    }

    /**
     * 找出 1~max 中第一个未占用角标，返回 2 位十进制字符串，例如 01、02、16。
     */
    public static String nextAvailableOrdinal(Collection<String> exists, int max) {
        Set<Integer> used = new LinkedHashSet<>();
        if (exists != null) {
            for (String item : exists) {
                Integer value = parseOrdinal(item, max);
                if (value != null) {
                    used.add(value);
                }
            }
        }
        for (int i = 1; i <= max; i++) {
            if (!used.contains(i)) {
                return String.format(Locale.ROOT, "%02d", i);
            }
        }
        return null;
    }

    /**
     * 将角标集合转成 A4 权限 bit mask。
     *
     * <p>例：选中角标 1、2、6，结果为 0x0023；选中角标 8，结果为 0x0080。</p>
     */
    public static String toBitMaskHex(Collection<Integer> ordinals, int max, int hexWidth) {
        if (ordinals == null || ordinals.isEmpty()) {
            throw exception(HOTEL_PROTOCOL_BIT_NUMBER_UTILS_017);
        }
        int mask = 0;
        for (Integer ordinal : ordinals) {
            if (ordinal == null || ordinal < 1 || ordinal > max) {
                throw exception(HOTEL_PROTOCOL_BIT_NUMBER_UTILS_016, max);
            }
            mask |= (1 << (ordinal - 1));
        }
        return String.format(Locale.ROOT, "%0" + hexWidth + "X", mask);
    }

    public static String toBuildMaskHex(Collection<Integer> buildOrdinals) {
        return toBitMaskHex(buildOrdinals, MAX_BUILD_BIT_NUMBER, 2);
    }

    public static String toFloorMaskHex(Collection<Integer> floorOrdinals) {
        return toBitMaskHex(floorOrdinals, MAX_FLOOR_BIT_NUMBER, 4);
    }

    /**
     * 将角标转成 A2-06 使用的 3B HEX，例如 01 -> 000001，16 -> 000010。
     */
    public static String toThreeByteOrdinalHex(String raw, int max) {
        int value = parseRequiredOrdinal(raw, max);
        return String.format(Locale.ROOT, "%06X", value);
    }

    /**
     * A2-06 内容：前 3B 楼栋角标，后 3B 楼层角标。
     */
    public static String buildA206Content(String buildBitNumber, String floorBitNumber) {
        return toThreeByteOrdinalHex(buildBitNumber, MAX_BUILD_BIT_NUMBER)
                + toThreeByteOrdinalHex(floorBitNumber, MAX_FLOOR_BIT_NUMBER);
    }
}
