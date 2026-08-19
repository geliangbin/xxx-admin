package com.nexloko.lkl.framework.iot.core.protocol;

import com.nexloko.lkl.framework.iot.core.LklMqttTopicParser;
import com.nexloko.lkl.framework.iot.core.util.LklHexUtils;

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

    private static final int MAC_BYTES = 6;
    private static final int DOWNLINK_FIXED_BYTES = 1 + MAC_BYTES + 1 + 1 + 1;
    private static final int UPLINK_FIXED_BYTES = 1 + MAC_BYTES + 4 + 3 + 1 + 1 + 1;

    private LklGatewayMqttFrameCodec() {
    }

    /**
     * 构建下行 payload：50 + gatewayMac(6B) + cmdType + cmdSubType + len + content。
     */
    public static byte[] buildDownlink(String gatewayMac, int cmdType, int cmdSubType, byte[] content) {
        byte[] macBytes = macToBytes(gatewayMac);
        byte[] body = content == null ? new byte[0] : Arrays.copyOf(content, content.length);
        if (body.length > 0xFF) {
            throw new IllegalArgumentException("单帧content长度不能超过255字节，当前=" + body.length);
        }
        int totalLength = DOWNLINK_FIXED_BYTES + body.length;
        if (totalLength > MAX_PAYLOAD_BYTES) {
            throw new IllegalArgumentException("MQTT payload不能超过2K字节，当前=" + totalLength);
        }
        byte[] payload = new byte[totalLength];
        int index = 0;
        payload[index++] = (byte) DOWNLINK_HEAD;
        System.arraycopy(macBytes, 0, payload, index, MAC_BYTES);
        index += MAC_BYTES;
        payload[index++] = requireOneByte(cmdType, "cmdType");
        payload[index++] = requireOneByte(cmdSubType, "cmdSubType");
        payload[index++] = requireOneByte(body.length, "contentLength");
        System.arraycopy(body, 0, payload, index, body.length);
        return payload;
    }

    public static byte[] buildDownlinkHex(String gatewayMac, String cmdTypeHex, String cmdSubTypeHex, String contentHex) {
        return buildDownlink(gatewayMac, oneByteFromHex(cmdTypeHex, "cmdType"),
                oneByteFromHex(cmdSubTypeHex, "cmdSubType"), LklHexUtils.fromHex(contentHex));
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
        throw new IllegalArgumentException("不支持的网关MQTT帧头，期望50/51，实际=" + String.format("%02X", head)
                + "。如果实际发送的是ASCII十六进制字符串，请改成发送真实byte[]。payloadHex="
                + LklHexUtils.abbreviateHex(payload, 120));
    }

    public static LklGatewayMqttFrame parseDownlink(byte[] payload) {
        requirePayload(payload);
        requireHead(payload, DOWNLINK_HEAD);
        if (payload.length < DOWNLINK_FIXED_BYTES) {
            throw new IllegalArgumentException("下行payload长度不足，至少" + DOWNLINK_FIXED_BYTES + "字节，实际=" + payload.length);
        }
        int contentLength = unsigned(payload[9]);
        requireExactLength(payload, DOWNLINK_FIXED_BYTES, contentLength, "下行");
        byte[] content = Arrays.copyOfRange(payload, DOWNLINK_FIXED_BYTES, payload.length);
        return new LklGatewayMqttFrame(
                LklGatewayMqttFrame.Direction.DOWNLINK,
                unsigned(payload[0]),
                macToHex(payload, 1),
                unsigned(payload[7]),
                unsigned(payload[8]),
                contentLength,
                content,
                payload,
                null,
                null);
    }

    public static LklGatewayMqttFrame parseUplink(byte[] payload) {
        requirePayload(payload);
        requireHead(payload, UPLINK_HEAD);
        if (payload.length < UPLINK_FIXED_BYTES) {
            throw new IllegalArgumentException("上行payload长度不足，至少" + UPLINK_FIXED_BYTES + "字节，实际=" + payload.length);
        }
        int contentLength = unsigned(payload[16]);
        requireExactLength(payload, UPLINK_FIXED_BYTES, contentLength, "上行");
        long utcSeconds = readUnsignedInt32(payload, 7);
        int logId = readUnsignedInt24(payload, 11);
        byte[] content = Arrays.copyOfRange(payload, UPLINK_FIXED_BYTES, payload.length);
        return new LklGatewayMqttFrame(
                LklGatewayMqttFrame.Direction.UPLINK,
                unsigned(payload[0]),
                macToHex(payload, 1),
                unsigned(payload[14]),
                unsigned(payload[15]),
                contentLength,
                content,
                payload,
                utcSeconds,
                logId);
    }

    public static String payloadHexForDownlink(String gatewayMac, int cmdType, int cmdSubType, byte[] content) {
        return LklHexUtils.toHex(buildDownlink(gatewayMac, cmdType, cmdSubType, content));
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
            throw new IllegalArgumentException("MQTT帧头不匹配，期望=" + String.format("%02X", expectedHead)
                    + ", 实际=" + String.format("%02X", actual));
        }
    }

    private static void requireExactLength(byte[] payload, int fixedLength, int contentLength, String direction) {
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

    private static int readUnsignedInt24(byte[] bytes, int offset) {
        return (unsigned(bytes[offset]) << 16)
                | (unsigned(bytes[offset + 1]) << 8)
                | unsigned(bytes[offset + 2]);
    }

    private static int unsigned(byte value) {
        return value & 0xFF;
    }
}
