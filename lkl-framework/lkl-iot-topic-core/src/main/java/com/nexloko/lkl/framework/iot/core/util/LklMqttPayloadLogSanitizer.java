package com.nexloko.lkl.framework.iot.core.util;

import com.nexloko.lkl.framework.iot.core.protocol.LklGatewayMqttFrameCodec;

import java.nio.charset.StandardCharsets;

/**
 * MQTT 二进制载荷日志脱敏器。
 *
 * <p>只影响日志展示，不修改真正发布/消费的 payload。当前至少屏蔽：</p>
 * <ul>
 *     <li>0x50 F0/02：WIFI 密码；</li>
 *     <li>0x50 F0/09：读卡 A 密钥；</li>
 *     <li>0x51 C3/01、C3/02：F0 配置回传（可能包含密码/密钥）。</li>
 * </ul>
 */
public final class LklMqttPayloadLogSanitizer {

    private static final String REDACTED_F0 = "<REDACTED:SENSITIVE_F0>";
    private static final String REDACTED_CONFIG_REPORT = "<REDACTED:CONFIG_REPORT>";

    private LklMqttPayloadLogSanitizer() {
    }

    public static String safeHex(byte[] payload, int maxBytes) {
        byte[] protocol = decodeAsciiHexIfNecessary(payload);
        if (protocol != null && protocol.length > 0) {
            int head = protocol[0] & 0xFF;
            if (head == LklGatewayMqttFrameCodec.DOWNLINK_HEAD && protocol.length >= 14) {
                int type = protocol[11] & 0xFF;
                int subType = protocol[12] & 0xFF;
                if (type == 0xF0 && (subType == 0x02 || subType == 0x09)) {
                    return REDACTED_F0;
                }
            }
            if (head == LklGatewayMqttFrameCodec.UPLINK_HEAD && protocol.length >= 18) {
                int type = protocol[15] & 0xFF;
                int subType = protocol[16] & 0xFF;
                if (type == 0xC3 && (subType == 0x01 || subType == 0x02)) {
                    return REDACTED_CONFIG_REPORT;
                }
            }
        }
        return LklHexUtils.abbreviateHex(payload, maxBytes);
    }

    private static byte[] decodeAsciiHexIfNecessary(byte[] payload) {
        if (payload == null || payload.length == 0) {
            return payload;
        }
        if ((payload[0] & 0xFF) == LklGatewayMqttFrameCodec.DOWNLINK_HEAD
                || (payload[0] & 0xFF) == LklGatewayMqttFrameCodec.UPLINK_HEAD) {
            return payload;
        }
        String text = new String(payload, StandardCharsets.US_ASCII).trim();
        if (text.length() < 2 || (text.length() & 1) != 0 || !text.matches("(?i)^[0-9a-f]+$")) {
            return payload;
        }
        try {
            return LklHexUtils.fromHex(text);
        } catch (RuntimeException ignored) {
            return payload;
        }
    }
}
