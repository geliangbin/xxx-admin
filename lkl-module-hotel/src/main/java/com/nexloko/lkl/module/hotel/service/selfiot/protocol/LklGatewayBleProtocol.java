package com.nexloko.lkl.module.hotel.service.selfiot.protocol;

import cn.hutool.core.util.StrUtil;
import com.nexloko.lkl.framework.iot.core.protocol.LklGatewayMqttFrameCodec;
import com.nexloko.lkl.framework.iot.core.util.LklHexUtils;

import java.io.ByteArrayOutputStream;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * LKL 自有网关 BLE 子设备协议工具。
 *
 * <p>网关 MQTT 帧本身由 {@link LklGatewayMqttFrameCodec} 编解码；本类只处理 content 中
 * F004/F210/F211 等业务指令与上行日志内容。</p>
 */
public final class LklGatewayBleProtocol {

    public static final int LOG_TYPE_GATEWAY_EVENT = 0xCF;
    public static final int LOG_SUB_TYPE_GATEWAY_SNAPSHOT = 0x01;

    public static final int LOG_TYPE_BLE_PASSTHROUGH = 0xC4;
    public static final int LOG_SUB_TYPE_LOCK_LOG = 0x01;

    public static final int LOG_TYPE_BLE_DIRECT = 0xC5;
    public static final int LOG_SUB_TYPE_DIRECT_CONNECTED = 0x01;
    public static final int LOG_SUB_TYPE_DIRECT_DISCONNECTED = 0x02;

    /** F00401 + MAC：配置网关 BLE 直连门锁。 */
    public static final byte[] F004_LOCK_CONFIG_PREFIX = new byte[]{(byte) 0xF0, 0x04, 0x01};

    private LklGatewayBleProtocol() {
    }

    public static byte[] buildDefaultDownlink(String gatewayMac,
                                              String targetMac,
                                              String action,
                                              Map<String, Object> payloadMap) {
        return buildDefaultDownlink(gatewayMac, LklGatewayMqttFrameCodec.currentCommandId(),
                targetMac, action, payloadMap);
    }

    public static byte[] buildDefaultDownlink(String gatewayMac,
                                              long commandId,
                                              String targetMac,
                                              String action,
                                              Map<String, Object> payloadMap) {
        if ("bind_child".equals(action) || "apply_config".equals(action)) {
            String childMac = firstText(payloadMap == null ? null : payloadMap.get("childMac"),
                    payloadMap == null ? null : payloadMap.get("targetMac"), targetMac);
            String protocol = firstText(payloadMap == null ? null : payloadMap.get("configProtocol"), payloadMap == null ? null : payloadMap.get("protocol"));
            if ("bind_child".equals(action) || "F00401+MAC".equalsIgnoreCase(protocol)
                    || (StrUtil.isNotBlank(childMac) && !normalizeMac(gatewayMac).equals(normalizeMac(childMac)))) {
                return LklGatewayMqttFrameCodec.buildDownlink(gatewayMac, commandId,
                        0xF0, 0x04, concat(new byte[]{0x01}, macBytes(childMac)));
            }
            throw new IllegalArgumentException("apply_config 未指定 F004 子设备配置，请在payload中传frameHex，或传cmdTypeHex/cmdSubTypeHex/contentHex");
        }
        if ("unbind_child".equals(action)) {
            String childMac = firstText(payloadMap == null ? null : payloadMap.get("childMac"),
                    payloadMap == null ? null : payloadMap.get("targetMac"), targetMac);
            // 协议文档明确 F00401+MAC 配置直连；未给出删除指令时，约定 F00400+MAC 作为解绑请求，便于固件侧兼容处理。
            return LklGatewayMqttFrameCodec.buildDownlink(gatewayMac, commandId,
                    0xF0, 0x04, concat(new byte[]{0x00}, macBytes(childMac)));
        }
        if ("open".equals(action)) {
            return LklGatewayMqttFrameCodec.buildDownlink(
                    gatewayMac, commandId, 0xF3, 0x01, macBytes(targetMac));
        }
        if ("close".equals(action)) {
            return LklGatewayMqttFrameCodec.buildDownlink(
                    gatewayMac, commandId, 0xF3, 0x02, macBytes(targetMac));
        }
        if ("turn_on".equals(action)) {
            return LklGatewayMqttFrameCodec.buildDownlink(gatewayMac, commandId,
                    0xF1, 0x01, powerContent(gatewayMac, targetMac, (byte) 0x01));
        }
        if ("turn_off".equals(action)) {
            return LklGatewayMqttFrameCodec.buildDownlink(gatewayMac, commandId,
                    0xF1, 0x01, powerContent(gatewayMac, targetMac, (byte) 0x00));
        }
        if ("query_status".equals(action)) {
            return LklGatewayMqttFrameCodec.buildDownlink(gatewayMac, commandId,
                    0xF2, 0x03,
                    StrUtil.isBlank(targetMac) || gatewayMac.equals(normalizeMac(targetMac))
                            ? new byte[]{(byte) 0xFF} : macBytes(targetMac));
        }
        if ("reboot".equals(action)) {
            // 指令表：F2100101 重启。帧结构已包含 type/subType/len，因此这里拆成 F2/10 + 01。
            return LklGatewayMqttFrameCodec.buildDownlink(
                    gatewayMac, commandId, 0xF2, 0x10, new byte[]{0x01});
        }
        throw new IllegalArgumentException("当前action没有默认MQTT协议映射，请在payload中传frameHex，或传cmdTypeHex/cmdSubTypeHex/contentHex: action=" + action);
    }

    public static Map<String, Object> parseGatewaySnapshot(byte[] content) {
        Map<String, Object> map = new LinkedHashMap<>();
        if (content == null) {
            return map;
        }
        map.put("contentHex", LklHexUtils.toHex(content));
        if (content.length >= 18) {
            map.put("wifiMac", macToHex(content, 0));
            map.put("wifiFirmwareVersion", oneByteHex(content[6]));
            map.put("meshMac", macToHex(content, 7));
            map.put("meshFirmwareVersion", oneByteHex(content[13]));
            map.put("hardwareFlag", oneByteHex(content[14]));
            map.put("configuredDirectDeviceCount", unsigned(content[15]));
            map.put("bleDirectStateMask", unsigned(content[16]));
            map.put("bleDirectStateMaskHex", oneByteHex(content[16]));
            map.put("configuredSearchDeviceCount", unsigned(content[17]));
        }
        return map;
    }

    public static ParsedChildContent parseChildContent(byte[] content) {
        if (content == null || content.length == 0) {
            return null;
        }
        byte[] bytes = Arrays.copyOf(content, content.length);
        if (bytes.length >= 9 && startsWith(bytes, F004_LOCK_CONFIG_PREFIX)) {
            ParsedChildContent parsed = new ParsedChildContent();
            parsed.childMac = macToHex(bytes, 3);
            parsed.protocol = "F00401+MAC";
            if (bytes.length >= 10) {
                int next = unsigned(bytes[9]);
                if (next == 0xFF) {
                    parsed.found = false;
                } else {
                    parsed.found = true;
                    parsed.signalStrength = signed(bytes[9]);
                    parsed.broadcastHex = bytes.length > 10 ? LklHexUtils.toHex(Arrays.copyOfRange(bytes, 10, bytes.length)) : null;
                }
            }
            parsed.contentHex = LklHexUtils.toHex(bytes);
            return parsed;
        }
        if (bytes.length >= 6) {
            ParsedChildContent parsed = new ParsedChildContent();
            parsed.childMac = macToHex(bytes, 0);
            parsed.protocol = "MAC+PAYLOAD";
            parsed.broadcastHex = bytes.length > 6 ? LklHexUtils.toHex(Arrays.copyOfRange(bytes, 6, bytes.length)) : null;
            parsed.contentHex = LklHexUtils.toHex(bytes);
            return parsed;
        }
        return null;
    }

    public static String normalizeMac(String mac) {
        if (mac == null) {
            return null;
        }
        String value = mac.trim().replace(":", "").replace("-", "").replace(" ", "").toUpperCase();
        return value.isEmpty() ? null : value;
    }

    public static byte[] macBytes(String mac) {
        String value = normalizeMac(mac);
        if (value == null || value.length() != 12) {
            throw new IllegalArgumentException("MAC必须是6字节/12位HEX: " + mac);
        }
        return LklHexUtils.fromHex(value);
    }

    private static byte[] powerContent(String gatewayMac, String targetMac, byte state) {
        String target = normalizeMac(targetMac);
        String gateway = normalizeMac(gatewayMac);
        if (target == null || target.equals(gateway)) {
            return new byte[]{state};
        }
        return concat(macBytes(target), new byte[]{state});
    }

    private static byte[] concat(byte[] first, byte[] second) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try {
            out.write(first == null ? new byte[0] : first);
            out.write(second == null ? new byte[0] : second);
        } catch (Exception ex) {
            throw new IllegalStateException(ex);
        }
        return out.toByteArray();
    }

    private static boolean startsWith(byte[] bytes, byte[] prefix) {
        if (bytes.length < prefix.length) {
            return false;
        }
        for (int i = 0; i < prefix.length; i++) {
            if (bytes[i] != prefix[i]) {
                return false;
            }
        }
        return true;
    }

    private static String firstText(Object... values) {
        if (values == null) {
            return null;
        }
        for (Object value : values) {
            if (value == null) {
                continue;
            }
            String text = String.valueOf(value).trim();
            if (StrUtil.isNotBlank(text)) {
                return text;
            }
        }
        return null;
    }

    private static String macToHex(byte[] bytes, int offset) {
        return LklHexUtils.toHex(Arrays.copyOfRange(bytes, offset, offset + 6));
    }

    private static int unsigned(byte value) {
        return value & 0xFF;
    }

    private static int signed(byte value) {
        return value;
    }

    private static String oneByteHex(byte value) {
        return String.format("%02X", unsigned(value));
    }

    public static class ParsedChildContent {
        private String childMac;
        private String protocol;
        private Boolean found;
        private Integer signalStrength;
        private String broadcastHex;
        private String contentHex;

        public String getChildMac() {
            return childMac;
        }

        public String getProtocol() {
            return protocol;
        }

        public Boolean getFound() {
            return found;
        }

        public Integer getSignalStrength() {
            return signalStrength;
        }

        public String getBroadcastHex() {
            return broadcastHex;
        }

        public String getContentHex() {
            return contentHex;
        }
    }
}
