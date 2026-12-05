package com.nexloko.lkl.module.hotel.util;

import static com.nexloko.lkl.framework.common.exception.util.ServiceExceptionUtil.exception;

import static com.nexloko.lkl.module.hotel.exception.HotelExceptionSupport.exceptionWithCause;

import static com.nexloko.lkl.module.hotel.enums.HotelExceptionErrorCodeConstants.*;

import java.security.MessageDigest;
import java.time.Instant;
import java.util.Locale;

/**
 * 翼数网关门锁小指令工具。
 *
 * <p>注意：这里处理的是“翼数网关开锁小指令”，不是 BLE 完整 A0/A2/A4 指令。</p>
 * <ul>
 *     <li>A0 对时小指令：9B = A0 + messageId(3B) + 当前UTC(4B) + checksum(1B)</li>
 *     <li>A2 设置小指令：字段合计 12B = A2 + messageId(3B) + mode(1B) + content(6B) + checksum(1B)。
 *     文档标题写“10B”，但表格字段长度相加是 12B，这里按字段定义生成。</li>
 *     <li>A4 开锁小指令：10B = A4 + messageId(3B) + 有效期UTC(4B) + functionMode(1B) + checksum(1B)</li>
 * </ul>
 *
 * <p>当前项目已验证的小指令校验位使用 {@link LockUtil2#calcCrc1(String, String)} 同款算法：
 * 对校验位前面的完整帧字节做 MD5，转 HEX 后逐字符累加并对 0xFF 取模。BLE 完整协议仍由 {@link LockUtil2} 中
 * 带 3B 校验密码的方法处理，不能混用。</p>
 */
public final class SelfIotA4CommandUtil {

    private SelfIotA4CommandUtil() {}

    public static final String CMD_A0_TIME_SYNC = "A0";
    public static final String CMD_A2_SETTING = "A2";
    public static final String CMD_A4_OPEN = "A4";

    /** A2-0x01：设置卡扇区。 */
    public static final String A2_SET_CARD_SECTOR = "01";
    /** A2-0x02：设置卡扇区密码。 */
    public static final String A2_SET_SECTOR_PASSWORD = "02";
    /** A2-0x03：设置接收配对设备 MAC。 */
    public static final String A2_SET_PAIR_MAC = "03";
    /** A2-0x04：设置卡凭证。 */
    public static final String A2_SET_CREDENTIAL = "04";
    /** A2-0x05：删除卡凭证。 */
    public static final String A2_DELETE_CREDENTIAL = "05";
    /** A2-0x06：设置楼栋楼层标识。 */
    public static final String A2_SET_BUILDING_FLOOR = "06";
    /** A2-0x07：设置套房标识。 */
    public static final String A2_SET_SUITE = "07";
    /** A2-0x08：上传门锁历史记录。 */
    public static final String A2_UPLOAD_HISTORY = "08";
    /** A2-0x09：设置酒店 ID。 */
    public static final String A2_SET_HOTEL_ID = "09";
    /** A2-0x0A：客户卡基准 ID。 */
    public static final String A2_SET_CUSTOMER_BASE_ID = "0A";
    /** A2-0x0B：楼栋/通卡基准 ID。 */
    public static final String A2_SET_BUILDING_PASS_BASE_ID = "0B";
    /** A2-0x0C：上传对应配置信息。 */
    public static final String A2_UPLOAD_CONFIG = "0C";
    /** A2-0x0D：上传凭证值。 */
    public static final String A2_UPLOAD_CREDENTIAL = "0D";
    /** A2-0x0E：楼层卡基准 ID。 */
    public static final String A2_SET_FLOOR_BASE_ID = "0E";
    /** A2-0x0F：设置广播时间间隔。 */
    public static final String A2_SET_BROADCAST_INTERVAL = "0F";
    /** A2-0x10：设置房号分组信息。 */
    public static final String A2_SET_ROOM_GROUP = "10";

    /** A4-0x0D：开锁-干接点普通权限。 */
    public static final String A4_DRY_CONTACT_NORMAL = "0D";
    /** A4-0x0E：开锁-干接点应急权限。 */
    public static final String A4_DRY_CONTACT_EMERGENCY = "0E";

    /**
     * 生成 A0 对时小指令，UTC 使用当前真实 UTC 秒。
     */
    public static String buildA0TimeSyncCommand(String messageId) {
        return buildA0TimeSyncCommand(messageId, currentUtcHex());
    }

    /**
     * 生成 A0 对时小指令。
     *
     * @param messageId 3B 指令序号，可传十进制字符串或 HEX 字符串；最终左补 0 到 3B
     * @param utcTimeHex 4B UTC 秒 HEX；最终左补 0 到 4B
     */
    public static String buildA0TimeSyncCommand(String messageId, String utcTimeHex) {
        String body = CMD_A0_TIME_SYNC
                + leftPadHex(messageId, 3, "A0指令序号")
                + leftPadHex(utcTimeHex, 4, "A0当前UTC时间");
        return body + checksumMd5AsciiSumMod255(CMD_A0_TIME_SYNC, body.substring(2));
    }

    /**
     * 生成 A2 设置小指令。
     * <p>字段合计 12B；文档标题写“10B”，但表格字段含 6B 内容，实际 1+3+1+6+1=12B。</p>
     *
     * @param messageId 3B 指令序号
     * @param mode 1B 设置模式
     * @param content 6B 内容；不足 6B 前面补 0x00
     */
    public static String buildA2SettingCommand(String messageId, String mode, String content) {
        String body = CMD_A2_SETTING
                + leftPadHex(messageId, 3, "A2指令序号")
                + leftPadHex(mode, 1, "A2设置模式")
                + leftPadHex(content, 6, "A2设置内容");
        return body + checksumMd5AsciiSumMod255(CMD_A2_SETTING, body.substring(2));
    }

    /**
     * 生成 A4 干接点开锁小指令。
     *
     * @param messageId 3B 指令序号
     * @param validUtcTime 4B 有效期截止 UTC 秒 HEX
     * @param functionMode 1B 功能模式：0D 普通权限，0E 应急权限
     */
    public static String buildA4DryContactOpenCommand(String messageId,
                                                       String validUtcTime,
                                                       String functionMode) {
        String body = CMD_A4_OPEN
                + leftPadHex(messageId, 3, "A4指令序号")
                + leftPadHex(validUtcTime, 4, "A4有效期UTC时间")
                + leftPadHex(functionMode, 1, "A4干接点开门功能模式");
        return body + checksumMd5AsciiSumMod255(CMD_A4_OPEN, body.substring(2));
    }

    /**
     * 兼容旧调用：根据 int messageId 和有效秒数生成 A4 10B 小指令。
     */
    public static String build10ByteOpenCommand(int messageId, long validSeconds, String functionModeHex) {
        long validUtc = Instant.now().getEpochSecond() + Math.max(validSeconds, 1);
        return buildA4DryContactOpenCommand(
                Integer.toHexString(messageId & 0xFFFFFF),
                Long.toHexString(validUtc & 0xFFFFFFFFL),
                functionModeHex
        );
    }

    /** 当前 UTC 秒 4B HEX。 */
    public static String currentUtcHex() {
        return String.format(Locale.ROOT, "%08X", Instant.now().getEpochSecond() & 0xFFFFFFFFL);
    }

    /** 当前 UTC + N 秒 4B HEX。 */
    public static String futureUtcHex(int afterSeconds) {
        long validUtc = Instant.now().getEpochSecond() + Math.max(afterSeconds, 0);
        return String.format(Locale.ROOT, "%08X", validUtc & 0xFFFFFFFFL);
    }

    /** 统计 HEX 字节数。 */
    public static int byteCount(String hex) {
        return cleanHex(hex).length() / 2;
    }

    /**
     * 小指令校验位：与 LockUtil2.calcCrc1 保持一致。
     * 算法：MD5(指令头 + body) -> MD5 HEX 字符串 -> 逐字符 ASCII 求和 -> sum % 0xFF。
     */
    public static String checksumMd5AsciiSumMod255(String header, String body) {
        String cmdHex = cleanHex(header);
        String bodyHex = cleanHex(body);
        if ((cmdHex.length() & 1) != 0 || (bodyHex.length() & 1) != 0) {
            throw exception(HOTEL_SELF_IOT_A4_COMMAND_009, header, body);
        }
        try {
            MessageDigest md5 = MessageDigest.getInstance("MD5");
            byte[] allBytes = hexStringToBytes(cmdHex + bodyHex);
            byte[] md5Bytes = md5.digest(allBytes);
            String md5Hex = bytesToHex(md5Bytes).toUpperCase(Locale.ROOT);
            int sum = 0;
            for (int i = 0; i < md5Hex.length(); i++) {
                sum += md5Hex.charAt(i);
            }
            return String.format(Locale.ROOT, "%02X", sum % 0xFF);
        } catch (Exception e) {
            throw exceptionWithCause(HOTEL_SELF_IOT_A4_COMMAND_010, e);
        }
    }

    /**
     * 兼容旧方法名，避免外部临时代码调用失败；实际已不再是 XOR。
     */
    @Deprecated
    public static String checksumXor(String hex) {
        String value = cleanHex(hex);
        if (value.length() < 2) {
            throw exception(HOTEL_SELF_IOT_A4_COMMAND_011, hex);
        }
        return checksumMd5AsciiSumMod255(value.substring(0, 2), value.substring(2));
    }


    private static byte[] hexStringToBytes(String hex) {
        int len = hex.length();
        byte[] result = new byte[len / 2];
        for (int i = 0; i < len; i += 2) {
            result[i / 2] = (byte) Integer.parseInt(hex.substring(i, i + 2), 16);
        }
        return result;
    }

    private static String bytesToHex(byte[] bytes) {
        StringBuilder sb = new StringBuilder(bytes.length * 2);
        for (byte b : bytes) {
            sb.append(String.format(Locale.ROOT, "%02X", b));
        }
        return sb.toString();
    }

    /** 去掉 0x、冒号、横杠、空格等分隔符，只保留 HEX 并转大写。 */
    public static String cleanHex(String value) {
        if (value == null) {
            return "";
        }
        return value.replace("0x", "")
                .replace("0X", "")
                .replaceAll("[^0-9A-Fa-f]", "")
                .toUpperCase(Locale.ROOT);
    }

    /** 左补 0 到固定字节长度。 */
    public static String leftPadHex(String value, int byteLen, String fieldName) {
        String hex = cleanHex(value);
        int targetLen = byteLen * 2;
        if (hex.length() > targetLen) {
            throw exception(HOTEL_SELF_IOT_A4_COMMAND_012, fieldName, byteLen, value);
        }
        while (hex.length() < targetLen) {
            hex = "0" + hex;
        }
        return hex;
    }
}

