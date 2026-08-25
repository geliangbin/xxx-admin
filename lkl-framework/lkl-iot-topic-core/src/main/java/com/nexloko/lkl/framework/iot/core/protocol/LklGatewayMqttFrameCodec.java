package com.nexloko.lkl.framework.iot.core.protocol;

import com.nexloko.lkl.framework.iot.core.LklMqttTopicParser;
import com.nexloko.lkl.framework.iot.core.util.LklHexUtils;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Arrays;

/**
 * LKL 网关 MQTT 二进制帧编解码器。
 *
 * <p>该类只处理 MQTT payload 内部的二进制协议，不负责 MQTT topic 的订阅或发布。</p>
 */
public final class LklGatewayMqttFrameCodec {

    /** 下行：云端 -> 网关。 */
    public static final int DOWNLINK_HEAD = 0x50;
    /** 上行：网关 -> 云端。 */
    public static final int UPLINK_HEAD = 0x51;
    /** 协议约定 payload 最大 2K 字节。 */
    public static final int MAX_PAYLOAD_BYTES = 2048;

    public static final int MAC_BYTES = 6;
    /** 50 + MAC(6B) + commandId(4B) + type + subType + len。 */
    public static final int DOWNLINK_CORE_FIXED_BYTES = 1 + MAC_BYTES + 4 + 1 + 1 + 1;
    /** 协议  的完整下行尾部：checkPassword(3B) + checksum(1B)。 */
    public static final int DOWNLINK_TRAILER_BYTES = 3 + 1;
    /** 51 + MAC(6B) + UTC(4B) + logId(4B) + type + subType + len。 */
    public static final int UPLINK_FIXED_BYTES = 1 + MAC_BYTES + 4 + 4 + 1 + 1 + 1;

    private static final int DOWNLINK_COMMAND_ID_OFFSET = 7;
    private static final int DOWNLINK_TYPE_OFFSET = 11;
    private static final int DOWNLINK_SUB_TYPE_OFFSET = 12;
    private static final int DOWNLINK_LENGTH_OFFSET = 13;
    private static final int UPLINK_UTC_OFFSET = 7;
    private static final int UPLINK_LOG_ID_OFFSET = 11;
    private static final int UPLINK_TYPE_OFFSET = 15;
    private static final int UPLINK_SUB_TYPE_OFFSET = 16;
    private static final int UPLINK_LENGTH_OFFSET = 17;

    private LklGatewayMqttFrameCodec() {
    }

    /**
     * 使用当前 UTC 秒生成 4 字节 commandId，构建截图定义的下行核心帧。
     */
    public static byte[] buildDownlink(String gatewayMac, int cmdType, int cmdSubType, byte[] content) {
        return buildDownlink(gatewayMac, currentCommandId(), cmdType, cmdSubType, content);
    }

    /**
     * 构建下行核心帧：50 + gatewayMac(6B) + commandId(4B) + cmdType
     * + cmdSubType + len + content。
     */
    public static byte[] buildDownlink(String gatewayMac,
                                       long commandId,
                                       int cmdType,
                                       int cmdSubType,
                                       byte[] content) {
        return buildDownlinkInternal(gatewayMac, commandId, cmdType, cmdSubType, content, null, null);
    }

    /**
     * 构建协议  完整下行帧，在 content 后追加 3B 校验密码与 1B 校验位。
     *
     * <p>附件没有给出校验密码和校验位算法，因此本方法只接收设备厂商计算好的原始字节，
     * 不在公共编解码器中猜测算法。</p>
     */
    public static byte[] buildDownlink(String gatewayMac,
                                       long commandId,
                                       int cmdType,
                                       int cmdSubType,
                                       byte[] content,
                                       byte[] checkPassword,
                                       int checksum) {
        return buildDownlinkInternal(gatewayMac, commandId, cmdType, cmdSubType,
                content, requireCheckPassword(checkPassword), requireOneByte(checksum, "checksum"));
    }

    private static byte[] buildDownlinkInternal(String gatewayMac,
                                                long commandId,
                                                int cmdType,
                                                int cmdSubType,
                                                byte[] content,
                                                byte[] checkPassword,
                                                Byte checksum) {
        byte[] macBytes = macToBytes(gatewayMac);
        byte[] body = content == null ? new byte[0] : Arrays.copyOf(content, content.length);
        requireUnsignedInt32(commandId, "commandId");
        requireContentLength(body);

        boolean withTrailer = checkPassword != null && checksum != null;
        int totalLength = DOWNLINK_CORE_FIXED_BYTES + body.length
                + (withTrailer ? DOWNLINK_TRAILER_BYTES : 0);
        requireTotalLength(totalLength);

        byte[] payload = new byte[totalLength];
        int index = 0;
        payload[index++] = (byte) DOWNLINK_HEAD;
        System.arraycopy(macBytes, 0, payload, index, MAC_BYTES);
        index += MAC_BYTES;
        writeUnsignedInt32(payload, index, commandId);
        index += 4;
        payload[index++] = requireOneByte(cmdType, "cmdType");
        payload[index++] = requireOneByte(cmdSubType, "cmdSubType");
        payload[index++] = requireOneByte(body.length, "contentLength");
        System.arraycopy(body, 0, payload, index, body.length);
        index += body.length;
        if (withTrailer) {
            System.arraycopy(checkPassword, 0, payload, index, 3);
            index += 3;
            payload[index] = checksum;
        }
        return payload;
    }

    public static byte[] buildDownlinkHex(String gatewayMac,
                                          String cmdTypeHex,
                                          String cmdSubTypeHex,
                                          String contentHex) {
        return buildDownlink(gatewayMac,
                oneByteFromHex(cmdTypeHex, "cmdType"),
                oneByteFromHex(cmdSubTypeHex, "cmdSubType"),
                LklHexUtils.fromHex(contentHex));
    }

    public static byte[] buildDownlinkHex(String gatewayMac,
                                          long commandId,
                                          String cmdTypeHex,
                                          String cmdSubTypeHex,
                                          String contentHex) {
        return buildDownlink(gatewayMac, commandId,
                oneByteFromHex(cmdTypeHex, "cmdType"),
                oneByteFromHex(cmdSubTypeHex, "cmdSubType"),
                LklHexUtils.fromHex(contentHex));
    }

    public static byte[] buildDownlinkHex(String gatewayMac,
                                          long commandId,
                                          String cmdTypeHex,
                                          String cmdSubTypeHex,
                                          String contentHex,
                                          String checkPasswordHex,
                                          String checksumHex) {
        return buildDownlink(gatewayMac, commandId,
                oneByteFromHex(cmdTypeHex, "cmdType"),
                oneByteFromHex(cmdSubTypeHex, "cmdSubType"),
                LklHexUtils.fromHex(contentHex),
                LklHexUtils.fromHex(checkPasswordHex),
                oneByteFromHex(checksumHex, "checksum"));
    }

    /**
     * 构建上行 payload：51 + gatewayMac(6B) + utc(4B) + logId(4B)
     * + logType + logSubType + len + content。
     */
    public static byte[] buildUplink(String gatewayMac,
                                     long utcSeconds,
                                     long logId,
                                     int logType,
                                     int logSubType,
                                     byte[] content) {
        byte[] macBytes = macToBytes(gatewayMac);
        byte[] body = content == null ? new byte[0] : Arrays.copyOf(content, content.length);
        requireUnsignedInt32(utcSeconds, "utcSeconds");
        requireUnsignedInt32(logId, "logId");
        requireContentLength(body);
        int totalLength = UPLINK_FIXED_BYTES + body.length;
        requireTotalLength(totalLength);

        byte[] payload = new byte[totalLength];
        int index = 0;
        payload[index++] = (byte) UPLINK_HEAD;
        System.arraycopy(macBytes, 0, payload, index, MAC_BYTES);
        index += MAC_BYTES;
        writeUnsignedInt32(payload, index, utcSeconds);
        index += 4;
        writeUnsignedInt32(payload, index, logId);
        index += 4;
        payload[index++] = requireOneByte(logType, "logType");
        payload[index++] = requireOneByte(logSubType, "logSubType");
        payload[index++] = requireOneByte(body.length, "contentLength");
        System.arraycopy(body, 0, payload, index, body.length);
        return payload;
    }

    public static byte[] buildUplinkHex(String gatewayMac,
                                        long utcSeconds,
                                        long logId,
                                        String logTypeHex,
                                        String logSubTypeHex,
                                        String contentHex) {
        return buildUplink(gatewayMac, utcSeconds, logId,
                oneByteFromHex(logTypeHex, "logType"),
                oneByteFromHex(logSubTypeHex, "logSubType"),
                LklHexUtils.fromHex(contentHex));
    }

    public static LklGatewayMqttFrame parse(byte[] payload) {
        requirePayload(payload);
        int head = unsigned(payload[0]);
        if (head == DOWNLINK_HEAD) {
            return parseDownlink(payload);
        }
        if (head == UPLINK_HEAD) {
            return parseUplink(payload);
        }
        throw new IllegalArgumentException("不支持的网关MQTT帧头，期望50/51，实际="
                + String.format("%02X", head)
                + "。如果实际发送的是ASCII十六进制字符串，请改成发送真实byte[]。payloadHex="
                + LklHexUtils.abbreviateHex(payload, 120));
    }

    public static LklGatewayMqttFrame parseDownlink(byte[] payload) {
        requirePayload(payload);
        requireHead(payload, DOWNLINK_HEAD);
        if (payload.length < DOWNLINK_CORE_FIXED_BYTES) {
            throw new IllegalArgumentException("下行payload长度不足，至少"
                    + DOWNLINK_CORE_FIXED_BYTES + "字节，实际=" + payload.length);
        }

        int contentLength = unsigned(payload[DOWNLINK_LENGTH_OFFSET]);
        int contentEnd = DOWNLINK_CORE_FIXED_BYTES + contentLength;
        boolean withTrailer;
        if (payload.length == contentEnd) {
            withTrailer = false;
        } else if (payload.length == contentEnd + DOWNLINK_TRAILER_BYTES) {
            withTrailer = true;
        } else {
            throw new IllegalArgumentException("下行payload长度不匹配，固定头="
                    + DOWNLINK_CORE_FIXED_BYTES + ", len=" + contentLength
                    + ", 核心帧总长=" + contentEnd
                    + ", 完整帧总长=" + (contentEnd + DOWNLINK_TRAILER_BYTES)
                    + ", 实际=" + payload.length
                    + ", payloadHex=" + LklHexUtils.abbreviateHex(payload, 160));
        }

        byte[] content = Arrays.copyOfRange(payload, DOWNLINK_CORE_FIXED_BYTES, contentEnd);
        byte[] checkPassword = withTrailer
                ? Arrays.copyOfRange(payload, contentEnd, contentEnd + 3) : null;
        Integer checksum = withTrailer ? unsigned(payload[contentEnd + 3]) : null;
        return new LklGatewayMqttFrame(
                LklGatewayMqttFrame.Direction.DOWNLINK,
                unsigned(payload[0]),
                macToHex(payload, 1),
                unsigned(payload[DOWNLINK_TYPE_OFFSET]),
                unsigned(payload[DOWNLINK_SUB_TYPE_OFFSET]),
                contentLength,
                content,
                payload,
                readUnsignedInt32(payload, DOWNLINK_COMMAND_ID_OFFSET),
                null,
                null,
                checkPassword,
                checksum);
    }

    public static LklGatewayMqttFrame parseUplink(byte[] payload) {
        requirePayload(payload);
        requireHead(payload, UPLINK_HEAD);
        if (payload.length < UPLINK_FIXED_BYTES) {
            throwKnownObsoleteLayout(payload, null);
            throw new IllegalArgumentException("上行payload长度不足，至少"
                    + UPLINK_FIXED_BYTES + "字节，实际=" + payload.length);
        }

        int contentLength = unsigned(payload[UPLINK_LENGTH_OFFSET]);
        try {
            requireExactLength(payload, UPLINK_FIXED_BYTES, contentLength, "上行");
        } catch (IllegalArgumentException ex) {
            throwKnownObsoleteLayout(payload, ex);
            throw ex;
        }

        byte[] content = Arrays.copyOfRange(payload, UPLINK_FIXED_BYTES, payload.length);
        return new LklGatewayMqttFrame(
                LklGatewayMqttFrame.Direction.UPLINK,
                unsigned(payload[0]),
                macToHex(payload, 1),
                unsigned(payload[UPLINK_TYPE_OFFSET]),
                unsigned(payload[UPLINK_SUB_TYPE_OFFSET]),
                contentLength,
                content,
                payload,
                null,
                readUnsignedInt32(payload, UPLINK_UTC_OFFSET),
                readUnsignedInt32(payload, UPLINK_LOG_ID_OFFSET),
                null,
                null);
    }

    /**
     * 解析 MQTT 实际收到的上行载荷。
     *
     * <p>正式设备协议以原始二进制为准。为兼容 mqtt.fx 误选 Plain/Text 模式的联调场景，
     * 当载荷是完整 ASCII HEX 文本时，先解码成真实 byte[] 再执行严格帧校验。</p>
     */
    public static LklGatewayMqttFrame parseUplinkPayload(byte[] mqttPayload) {
        byte[] normalized = normalizeUplinkPayload(mqttPayload);
        boolean decodedFromHexText = !Arrays.equals(mqttPayload, normalized);
        try {
            return parseUplink(normalized);
        } catch (IllegalArgumentException ex) {
            if (decodedFromHexText) {
                throw new IllegalArgumentException("MQTT payload检测为ASCII HEX文本，已兼容解码，"
                        + "但解码后的上行帧仍不合法：" + ex.getMessage(), ex);
            }
            throw ex;
        }
    }

    /**
     * 将 MQTT 上行载荷规范成协议 byte[]。原始二进制返回等值副本。
     */
    public static byte[] normalizeUplinkPayload(byte[] mqttPayload) {
        requirePayload(mqttPayload);
        if (unsigned(mqttPayload[0]) == UPLINK_HEAD) {
            return Arrays.copyOf(mqttPayload, mqttPayload.length);
        }
        byte[] decoded = tryDecodeAsciiHex(mqttPayload);
        if (decoded == null || decoded.length == 0) {
            return Arrays.copyOf(mqttPayload, mqttPayload.length);
        }
        int decodedHead = unsigned(decoded[0]);
        if (decodedHead != UPLINK_HEAD && decodedHead != DOWNLINK_HEAD) {
            return Arrays.copyOf(mqttPayload, mqttPayload.length);
        }
        if (decoded.length > MAX_PAYLOAD_BYTES) {
            throw new IllegalArgumentException("ASCII HEX解码后的MQTT payload不能超过2K字节，当前="
                    + decoded.length);
        }
        return decoded;
    }

    public static String payloadHexForDownlink(String gatewayMac,
                                               int cmdType,
                                               int cmdSubType,
                                               byte[] content) {
        return LklHexUtils.toHex(buildDownlink(gatewayMac, cmdType, cmdSubType, content));
    }

    public static String payloadHexForDownlink(String gatewayMac,
                                               long commandId,
                                               int cmdType,
                                               int cmdSubType,
                                               byte[] content) {
        return LklHexUtils.toHex(buildDownlink(gatewayMac, commandId, cmdType, cmdSubType, content));
    }

    public static String payloadHexForUplink(String gatewayMac,
                                             long utcSeconds,
                                             long logId,
                                             int logType,
                                             int logSubType,
                                             byte[] content) {
        return LklHexUtils.toHex(buildUplink(gatewayMac, utcSeconds, logId,
                logType, logSubType, content));
    }

    public static boolean isLikelyGatewayFrame(byte[] payload) {
        return payload != null && payload.length > 0
                && (unsigned(payload[0]) == DOWNLINK_HEAD || unsigned(payload[0]) == UPLINK_HEAD);
    }

    public static byte[] macToBytes(String gatewayMac) {
        String mac = LklMqttTopicParser.normalizeMac(gatewayMac);
        if (mac == null || mac.length() != 12) {
            throw new IllegalArgumentException("gatewayMac必须是6字节/12位HEX: " + gatewayMac);
        }
        return LklHexUtils.fromHex(mac);
    }

    public static String macToHex(byte[] payload, int offset) {
        if (payload == null || payload.length < offset + MAC_BYTES) {
            throw new IllegalArgumentException("MAC字节长度不足");
        }
        return LklHexUtils.toHex(Arrays.copyOfRange(payload, offset, offset + MAC_BYTES));
    }

    public static int oneByteFromHex(String hex, String name) {
        byte[] bytes = LklHexUtils.fromHex(hex);
        if (bytes.length != 1) {
            throw new IllegalArgumentException(name + "必须是1字节HEX，例如F0/01，实际=" + hex);
        }
        return unsigned(bytes[0]);
    }

    public static long currentCommandId() {
        long value = Instant.now().getEpochSecond();
        requireUnsignedInt32(value, "当前UTC秒");
        return value;
    }

    private static void requirePayload(byte[] payload) {
        if (payload == null || payload.length == 0) {
            throw new IllegalArgumentException("MQTT payload不能为空");
        }
        if (payload.length > MAX_PAYLOAD_BYTES) {
            throw new IllegalArgumentException("MQTT payload不能超过2K字节，当前=" + payload.length);
        }
    }

    private static void requireHead(byte[] payload, int expectedHead) {
        int actual = unsigned(payload[0]);
        if (actual != expectedHead) {
            throw new IllegalArgumentException("MQTT帧头不匹配，期望="
                    + String.format("%02X", expectedHead)
                    + ", 实际=" + String.format("%02X", actual));
        }
    }

    private static void requireContentLength(byte[] content) {
        if (content.length > 0xFF) {
            throw new IllegalArgumentException("单帧content长度不能超过255字节，当前=" + content.length);
        }
    }

    private static void requireTotalLength(int totalLength) {
        if (totalLength > MAX_PAYLOAD_BYTES) {
            throw new IllegalArgumentException("MQTT payload不能超过2K字节，当前=" + totalLength);
        }
    }

    private static void requireUnsignedInt32(long value, String name) {
        if (value < 0 || value > 0xFFFFFFFFL) {
            throw new IllegalArgumentException(name + "必须在无符号4字节范围内，实际=" + value);
        }
    }

    private static byte[] requireCheckPassword(byte[] value) {
        if (value == null || value.length != 3) {
            throw new IllegalArgumentException("checkPassword必须是3字节，实际="
                    + (value == null ? 0 : value.length));
        }
        return Arrays.copyOf(value, value.length);
    }

    private static void requireExactLength(byte[] payload,
                                           int fixedLength,
                                           int contentLength,
                                           String direction) {
        int expected = fixedLength + contentLength;
        if (payload.length != expected) {
            throw new IllegalArgumentException(direction + "payload长度不匹配，固定头=" + fixedLength
                    + ", len=" + contentLength + ", 期望总长=" + expected + ", 实际=" + payload.length
                    + ", payloadHex=" + LklHexUtils.abbreviateHex(payload, 160));
        }
    }

    private static byte requireOneByte(int value, String name) {
        if (value < 0 || value > 0xFF) {
            throw new IllegalArgumentException(name + "必须在0x00~0xFF范围内，实际=" + value);
        }
        return (byte) value;
    }

    private static long readUnsignedInt32(byte[] bytes, int offset) {
        return ((long) unsigned(bytes[offset]) << 24)
                | ((long) unsigned(bytes[offset + 1]) << 16)
                | ((long) unsigned(bytes[offset + 2]) << 8)
                | (long) unsigned(bytes[offset + 3]);
    }

    private static void writeUnsignedInt32(byte[] bytes, int offset, long value) {
        bytes[offset] = (byte) (value >>> 24);
        bytes[offset + 1] = (byte) (value >>> 16);
        bytes[offset + 2] = (byte) (value >>> 8);
        bytes[offset + 3] = (byte) value;
    }

    private static byte[] tryDecodeAsciiHex(byte[] payload) {
        for (byte value : payload) {
            if ((value & 0x80) != 0) {
                return null;
            }
        }
        try {
            return LklHexUtils.fromHex(new String(payload, StandardCharsets.US_ASCII));
        } catch (IllegalArgumentException ignored) {
            return null;
        }
    }

    private static void throwKnownObsoleteLayout(byte[] payload, IllegalArgumentException cause) {
        if (isCompactCommandLayout(payload)) {
            throw compactCommandLayoutException(cause);
        }
        if (isLegacyThreeByteLogIdLayout(payload)) {
            throw legacyThreeByteLogIdException(cause);
        }
    }

    /**
     * 识别把新下行结构仅改成 51 帧头的常见错误。
     */
    private static boolean isCompactCommandLayout(byte[] payload) {
        if (payload.length < DOWNLINK_CORE_FIXED_BYTES || unsigned(payload[0]) != UPLINK_HEAD) {
            return false;
        }
        int possibleCommandType = unsigned(payload[DOWNLINK_TYPE_OFFSET]);
        if (possibleCommandType < 0xF0 || possibleCommandType > 0xF3) {
            return false;
        }
        int coreLength = DOWNLINK_CORE_FIXED_BYTES + unsigned(payload[DOWNLINK_LENGTH_OFFSET]);
        return payload.length == coreLength
                || payload.length == coreLength + DOWNLINK_TRAILER_BYTES;
    }

    private static boolean isLegacyThreeByteLogIdLayout(byte[] payload) {
        if (payload.length < 17 || unsigned(payload[0]) != UPLINK_HEAD) {
            return false;
        }
        return payload.length == 17 + unsigned(payload[16]);
    }

    private static IllegalArgumentException compactCommandLayoutException(IllegalArgumentException cause) {
        String message = "检测到错误的上行短帧：51+MAC+commandId(4B)+cmdType+cmdSubType+len+content。"
                + "正确上行格式必须是51+MAC+UTC(4B)+logId(4B)+logType+logSubType+len+content；"
                + "F0配置上传请使用C3/02并把F0配置放入content";
        return cause == null ? new IllegalArgumentException(message)
                : new IllegalArgumentException(message, cause);
    }

    private static IllegalArgumentException legacyThreeByteLogIdException(IllegalArgumentException cause) {
        String message = "检测到旧版3字节logId上行帧；新版协议logId已经调整为4字节，"
                + "日志类型/子类型/长度偏移应为15/16/17";
        return cause == null ? new IllegalArgumentException(message)
                : new IllegalArgumentException(message, cause);
    }

    private static int unsigned(byte value) {
        return value & 0xFF;
    }
}
