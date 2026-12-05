package com.nexloko.lkl.framework.iot.core.protocol;

import com.nexloko.lkl.framework.iot.core.LklMqttTopicParser;
import com.nexloko.lkl.framework.iot.core.util.LklHexUtils;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.atomic.AtomicLong;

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
    /** 50 + MAC(6B) + commandId/logId(4B) + type + subType + len。 */
    public static final int DOWNLINK_CORE_FIXED_BYTES = 1 + MAC_BYTES + 4 + 1 + 1 + 1;
    /** 新版协议已确认下行不再携带 checkPassword(3B) + checksum(1B)。 */
    public static final int DOWNLINK_TRAILER_BYTES = 0;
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

    /**
     * 仅作为未接入持久化命令ID生成器时的本机兜底。随机起点 + 单调递增，
     * 避免旧实现使用 UTC 秒导致同一秒多条命令必然碰撞。正式业务命令仍应由业务层
     * 的 GatewayCommandIdGenerator + 数据库唯一键保证跨实例唯一。
     */
    private static final AtomicLong FALLBACK_COMMAND_SEQUENCE =
            new AtomicLong(ThreadLocalRandom.current().nextLong(0x1_0000_0000L));

    private LklGatewayMqttFrameCodec() {
    }

    /**
     * 使用本机 32 位单调序列生成 commandId，构建下行核心帧。
     * 业务持久化命令请优先由业务层生成并显式传入 commandId。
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
     * 兼容旧调用签名。新版协议已确认不需要校验密码和校验位，调用方不得继续传入尾部。
     */
    @Deprecated
    public static byte[] buildDownlink(String gatewayMac,
                                       long commandId,
                                       int cmdType,
                                       int cmdSubType,
                                       byte[] content,
                                       byte[] checkPassword,
                                       int checksum) {
        throw new IllegalArgumentException("新版MQTT下行协议已确认不需要checkPassword/checksum，请只发送核心帧");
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

        if (checkPassword != null || checksum != null) {
            throw new IllegalArgumentException("新版MQTT下行协议已确认不需要checkPassword/checksum，请只发送核心帧");
        }
        int totalLength = DOWNLINK_CORE_FIXED_BYTES + body.length;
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

    @Deprecated
    public static byte[] buildDownlinkHex(String gatewayMac,
                                          long commandId,
                                          String cmdTypeHex,
                                          String cmdSubTypeHex,
                                          String contentHex,
                                          String checkPasswordHex,
                                          String checksumHex) {
        throw new IllegalArgumentException("新版MQTT下行协议已确认不需要checkPassword/checksum，请只发送核心帧");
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
        if (payload.length != contentEnd) {
            throw new IllegalArgumentException("下行payload长度不匹配，新版协议不携带checkPassword/checksum，固定头="
                    + DOWNLINK_CORE_FIXED_BYTES + ", len=" + contentLength
                    + ", 期望总长=" + contentEnd
                    + ", 实际=" + payload.length
                    + ", payloadHex=" + LklHexUtils.abbreviateHex(payload, 160));
        }

        byte[] content = Arrays.copyOfRange(payload, DOWNLINK_CORE_FIXED_BYTES, contentEnd);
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
                null,
                null);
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
        List<LklGatewayMqttFrame> frames = parseUplinkPayloads(mqttPayload);
        if (frames.size() != 1) {
            throw new IllegalArgumentException("MQTT payload包含" + frames.size()
                    + "个连续上行帧；单帧接口不允许吞掉后续业务回执，请改用parseUplinkPayloads");
        }
        return frames.get(0);
    }

    /**
     * 解析 MQTT 实际收到的一个或多个连续上行帧。
     *
     * <p>实机存在一次 publish 中连续携带 C3/02 + C5/02 的情况。MQTT 本身只保证
     * payload 边界，不保证业务协议一定“一条 MQTT 消息 = 一帧”。因此必须按每帧自身
     * len 字段切分，不能用第一帧的期望长度与整个 MQTT payload 做相等校验。</p>
     *
     * <p>每一帧仍然复用 {@link #parseUplink(byte[])} 做严格校验；如果中间出现残帧、
     * 非 0x51 帧头或长度越界，会带 offset 抛错，避免静默丢帧或错误关联 ACK。</p>
     */
    public static List<LklGatewayMqttFrame> parseUplinkPayloads(byte[] mqttPayload) {
        byte[] normalized = normalizeUplinkPayload(mqttPayload);
        boolean decodedFromHexText = !Arrays.equals(mqttPayload, normalized);
        try {
            List<LklGatewayMqttFrame> frames = new ArrayList<>();
            int offset = 0;
            while (offset < normalized.length) {
                int remaining = normalized.length - offset;
                if (remaining < UPLINK_FIXED_BYTES) {
                    throw new IllegalArgumentException("上行多帧payload存在残帧，offset=" + offset
                            + ", 剩余=" + remaining + ", 至少需要=" + UPLINK_FIXED_BYTES
                            + ", payloadHex=" + LklHexUtils.abbreviateHex(normalized, 200));
                }
                int head = unsigned(normalized[offset]);
                if (head != UPLINK_HEAD) {
                    throw new IllegalArgumentException("上行多帧payload帧头错误，offset=" + offset
                            + ", 期望51，实际=" + String.format("%02X", head)
                            + ", payloadHex=" + LklHexUtils.abbreviateHex(normalized, 200));
                }
                int contentLength = unsigned(normalized[offset + UPLINK_LENGTH_OFFSET]);
                int frameLength = UPLINK_FIXED_BYTES + contentLength;
                if (frameLength > remaining) {
                    // 第一帧自身就不完整时，复用旧单帧解析器保留历史错误布局诊断
                    // （例如旧 compact frame 会提示缺少 utc/logId 4B 等），避免升级后错误信息退化。
                    if (offset == 0) {
                        return java.util.Collections.singletonList(parseUplink(normalized));
                    }
                    throw new IllegalArgumentException("上行多帧payload长度不足，offset=" + offset
                            + ", 固定头=" + UPLINK_FIXED_BYTES + ", len=" + contentLength
                            + ", 当前帧期望=" + frameLength + ", 剩余=" + remaining
                            + ", payloadHex=" + LklHexUtils.abbreviateHex(normalized, 200));
                }
                byte[] framePayload = Arrays.copyOfRange(normalized, offset, offset + frameLength);
                try {
                    frames.add(parseUplink(framePayload));
                } catch (IllegalArgumentException ex) {
                    throw new IllegalArgumentException("上行多帧payload第" + (frames.size() + 1)
                            + "帧解析失败，offset=" + offset + "：" + ex.getMessage(), ex);
                }
                offset += frameLength;
            }
            if (frames.isEmpty()) {
                throw new IllegalArgumentException("MQTT上行payload未解析出任何协议帧");
            }
            return frames;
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
        return FALLBACK_COMMAND_SEQUENCE.updateAndGet(value -> (value + 1L) & 0xFFFF_FFFFL);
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
        return payload.length == coreLength;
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
