package com.nexloko.lkl.module.hotel.util;

import static com.nexloko.lkl.framework.common.exception.util.ServiceExceptionUtil.exception;

import static com.nexloko.lkl.module.hotel.exception.HotelExceptionSupport.exceptionWithCause;

import static com.nexloko.lkl.module.hotel.enums.HotelExceptionErrorCodeConstants.*;

import java.util.Collection;
import java.util.Locale;

/**
 * A4 制卡楼栋/楼层标识生成工具。
 *
 * <p>设计目的：</p>
 * <ul>
 *     <li>独立提供给 B 端业务复用；</li>
 *     <li>不修改 WriteCardServiceImpl 现有任何制卡方法和调用链；</li>
 *     <li>算法与现有制卡逻辑 toProtocolBitMaskHex 完全一致。</li>
 * </ul>
 *
 * <p>协议规则：</p>
 * <ul>
 *     <li>楼栋使用 h_build.bit_number，范围 1~8，生成 1B / 2 位 HEX bit mask；</li>
 *     <li>楼层使用 h_floor.bit_number，范围 1~16，生成 2B / 4 位 HEX bit mask；</li>
 *     <li>bitNumber 为 1-based：mask |= 1 &lt;&lt; (bitNumber - 1)。</li>
 * </ul>
 *
 * <p>注意：这里的 bitNumber 是数据库持久化的协议位号，不能使用楼栋 code、
 * floor_number、数据库 id 或列表顺序替代。</p>
 */
public final class CardBuildingFloorIdentifierUtil {

    public static void main(String[] args) {

        System.out.println("================ 楼层 bit=4 测试 ================");

        testFloor(
                "楼层 bit=4",
                java.util.Arrays.asList("4")
        );
    }


    /**
     * 测试楼层标识。
     */
    private static void testFloor(String name,
                                  Collection<String> bitNumbers) {

        String result = generateFloorIdentifier(bitNumbers);

        System.out.printf(
                "%-25s bitNumbers=%-40s result=%s%n",
                name,
                bitNumbers,
                result
        );
    }



    private static final int BUILD_MAX_BIT = 8;
    private static final int BUILD_HEX_WIDTH = 2;

    private static final int FLOOR_MAX_BIT = 16;
    private static final int FLOOR_HEX_WIDTH = 4;

    private CardBuildingFloorIdentifierUtil() {
    }

    /**
     * 生成楼栋标识。
     *
     * <p>入参必须是 h_build.bit_number。</p>
     * <pre>
     * ["1"]      -> "01"
     * ["2"]      -> "02"
     * ["1", "3"] -> "05"
     * ["1", "8"] -> "81"
     * </pre>
     *
     * @param buildBitNumbers 楼栋协议位号集合，范围 1~8
     * @return 2 位大写 HEX 楼栋标识
     */
    public static String generateBuildIdentifier(Collection<String> buildBitNumbers) {
        return generateIdentifier(buildBitNumbers, BUILD_MAX_BIT, BUILD_HEX_WIDTH, "楼栋");
    }

    /**
     * 生成楼层标识。
     *
     * <p>入参必须是 h_floor.bit_number。</p>
     * <pre>
     * ["1"]           -> "0001"
     * ["2"]           -> "0002"
     * ["1", "3"]      -> "0005"
     * ["1", "2", "5"] -> "0013"
     * ["1", "16"]     -> "8001"
     * </pre>
     *
     * @param floorBitNumbers 楼层协议位号集合，范围 1~16
     * @return 4 位大写 HEX 楼层标识
     */
    public static String generateFloorIdentifier(Collection<String> floorBitNumbers) {
        return generateIdentifier(floorBitNumbers, FLOOR_MAX_BIT, FLOOR_HEX_WIDTH, "楼层");
    }

    /**
     * 与 WriteCardServiceImpl.toProtocolBitMaskHex 保持同一算法：
     * mask |= (1 << (bitNumber - 1))。
     */
    private static String generateIdentifier(Collection<String> bitNumbers,
                                             int maxBit,
                                             int hexWidth,
                                             String fieldName) {
        if (bitNumbers == null || bitNumbers.isEmpty()) {
            throw exception(HOTEL_CARD_BUILDING_FLOOR_IDENTIFIER_004, fieldName);
        }

        int mask = 0;
        for (String rawBitNumber : bitNumbers) {
            int bitNumber = parseBitNumber(rawBitNumber, maxBit, fieldName);
            mask |= (1 << (bitNumber - 1));
        }

        return String.format(Locale.ROOT, "%0" + hexWidth + "X", mask);
    }

    private static int parseBitNumber(String rawBitNumber,
                                      int maxBit,
                                      String fieldName) {
        if (rawBitNumber == null || rawBitNumber.trim().isEmpty()) {
            throw exception(HOTEL_CARD_BUILDING_FLOOR_IDENTIFIER_005, fieldName);
        }

        String value = rawBitNumber.trim();
        if (!value.matches("\\d+")) {
            throw exception(HOTEL_CARD_BUILDING_FLOOR_IDENTIFIER_006, fieldName, rawBitNumber);
        }

        final int bitNumber;
        try {
            bitNumber = Integer.parseInt(value);
        } catch (NumberFormatException ex) {
            throw exceptionWithCause(HOTEL_CARD_BUILDING_FLOOR_IDENTIFIER_007, ex, fieldName, rawBitNumber);
        }

        if (bitNumber < 1 || bitNumber > maxBit) {
            throw exception(HOTEL_CARD_BUILDING_FLOOR_IDENTIFIER_008, fieldName, rawBitNumber, maxBit);
        }

        return bitNumber;
    }
}
