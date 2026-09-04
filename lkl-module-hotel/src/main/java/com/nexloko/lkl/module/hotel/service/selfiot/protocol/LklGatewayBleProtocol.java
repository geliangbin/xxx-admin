package com.nexloko.lkl.module.hotel.service.selfiot.protocol;

import cn.hutool.core.util.StrUtil;
import com.nexloko.lkl.framework.common.util.json.JsonUtils;
import com.nexloko.lkl.framework.iot.core.protocol.LklGatewayMqttFrameCodec;
import com.nexloko.lkl.framework.iot.core.util.LklHexUtils;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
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

    /** F004 + 槽位(01~20) + MAC：配置网关 BLE 直连门锁。槽位字段本身为 1B。 */
    public static final byte[] F004_LOCK_CONFIG_PREFIX = new byte[]{(byte) 0xF0, 0x04};
    public static final int MAX_F004_DIRECT_LOCK_SLOTS = 20;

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
            String protocol = firstText(payloadMap == null ? null : payloadMap.get("configProtocol"),
                    payloadMap == null ? null : payloadMap.get("protocol"));
            if ("bind_child".equals(action) || "F00401+MAC".equalsIgnoreCase(protocol)
                    || (StrUtil.isNotBlank(childMac) && !normalizeMac(gatewayMac).equals(normalizeMac(childMac)))) {
                int marker = resolveF004Marker(payloadMap);
                return LklGatewayMqttFrameCodec.buildDownlink(gatewayMac, commandId,
                        0xF0, 0x04, concat(new byte[]{(byte) marker}, macBytes(childMac)));
            }
            throw new IllegalArgumentException("apply_config 未指定 F004 子设备配置，请在payload中传frameHex，或传cmdTypeHex/cmdSubTypeHex/contentHex");
        }
        if ("unbind_child".equals(action)) {
            // 上传协议只明确 F00401+MAC 是直连设备标识，没有定义 F00400=解绑。
            // fail-closed：禁止后台自行发明解绑字节，避免设备误执行。
            throw new UnsupportedOperationException("协议文档未定义F004解绑指令，已禁止自动发送F00400；请在固件协议确认后通过动态MQTT raw指令下发");
        }
        if ("open".equals(action) || "close".equals(action)) {
            String commandHex = firstText(payloadMap == null ? null : payloadMap.get("lockCommandHex"),
                    payloadMap == null ? null : payloadMap.get("bleCommandHex"),
                    payloadMap == null ? null : payloadMap.get("passthroughHex"));
            if (StrUtil.isBlank(commandHex)) {
                throw new IllegalArgumentException(action + " 必须提供真实门锁BLE协议payload：lockCommandHex/bleCommandHex；不能只发送门锁MAC");
            }
            byte[] lockCommand = LklHexUtils.fromHex(commandHex);
            if (lockCommand.length == 0) {
                throw new IllegalArgumentException(action + " 的门锁BLE协议payload不能为空");
            }
            return LklGatewayMqttFrameCodec.buildDownlink(
                    gatewayMac, commandId, 0xF3, 0x01, concat(macBytes(targetMac), lockCommand));
        }
        if ("turn_on".equals(action) || "turn_off".equals(action)) {
            String target = normalizeMac(targetMac);
            String gateway = normalizeMac(gatewayMac);
            if (target != null && !target.equals(gateway)) {
                throw new UnsupportedOperationException("协议文档未确认F1/01对子设备的MAC寻址格式，已禁止自动拼接MAC+state");
            }
            byte state = "turn_on".equals(action) ? (byte) 0x01 : (byte) 0x00;
            return LklGatewayMqttFrameCodec.buildDownlink(gatewayMac, commandId,
                    0xF1, 0x01, new byte[]{state});
        }
        if ("query_status".equals(action)) {
            // F2/03 语义是“立即上报5分钟事件包”；子设备状态由随后 C1/01 的 BLE bit mask 推导。
            return LklGatewayMqttFrameCodec.buildDownlink(gatewayMac, commandId,
                    0xF2, 0x03, new byte[]{(byte) 0xFF});
        }
        if ("reboot".equals(action)) {
            // 协议表：F2100101 重启。帧结构已包含 type/subType/len，因此 content=01。
            return LklGatewayMqttFrameCodec.buildDownlink(
                    gatewayMac, commandId, 0xF2, 0x10, new byte[]{0x01});
        }
        if ("upgrade".equals(action)) {
            // OTA 仍然只走既有 thing/service Topic。为了不丢 mqtt-client-test 中真正用于下载固件的 filepath，
            // 将参考工程 OTA JSON 作为 F1/08 的 content 发送，外层仍然是统一 0x50 二进制帧。
            // content(JSON UTF-8)：productId/deviceId/hardwareversion/filepath/softwareversion/time；
            // 子设备额外带 positionNo，由父网关按 child MAC/槽位转发 BLE OTA。
            byte[] content = buildOtaContent(gatewayMac, targetMac, payloadMap);
            return LklGatewayMqttFrameCodec.buildDownlink(gatewayMac, commandId, 0xF1, 0x08, content);
        }
        throw new IllegalArgumentException("当前action没有默认MQTT协议映射，请在payload中传frameHex，或传cmdTypeHex/cmdSubTypeHex/contentHex: action=" + action);
    }

    /**
     * F004 content 固定为 1B 槽位 + 6B MAC。业务侧将一个网关的门锁直连容量扩展为 20，
     * 因而开放槽位 1~20；序号 10~20 仍按单字节数值编码（0A~14），不是 ASCII 十进制。
     * 注意：当前已提供的上行资料中，网关 5 分钟事件包的 BLE 状态仍只有 1B bitmask，
     * 只能覆盖 directIndex 0~7。第 9~20 把锁的在线态不能依赖该 bitmask，需要依赖 C5 单锁事件
     * 或后续固件扩展状态字段。
     */
    private static int resolveF004Marker(Map<String, Object> payloadMap) {
        Integer positionNo = integerValue(payloadMap == null ? null : payloadMap.get("positionNo"));
        if (positionNo == null) {
            positionNo = 1;
        }
        if (positionNo < 1 || positionNo > MAX_F004_DIRECT_LOCK_SLOTS) {
            throw new IllegalArgumentException("F004直连门锁位置必须为1~" + MAX_F004_DIRECT_LOCK_SLOTS + "，实际=" + positionNo);
        }
        return positionNo;
    }

    /**
     * 构建 OTA 下行 content。字段名称直接沿用 mqtt-client-test，避免出现“后台保存了URL但硬件没收到URL”。
     *
     * <p>注意外层协议的 len 只有 1B，因此整个 JSON UTF-8 必须 <=255B；URL 过长时直接拒绝下发，
     * 由业务侧使用更短的对象存储下载地址/短链，而不是截断 URL。</p>
     */
    private static byte[] buildOtaContent(String gatewayMac, String targetMac, Map<String, Object> payloadMap) {
        String gateway = normalizeMac(gatewayMac);
        String target = normalizeMac(firstText(
                payloadMap == null ? null : payloadMap.get("targetMac"), targetMac));
        if (StrUtil.isBlank(target)) {
            target = gateway;
        }

        String fileUrl = firstText(
                payloadMap == null ? null : payloadMap.get("filepath"),
                payloadMap == null ? null : payloadMap.get("fileUrl"),
                payloadMap == null ? null : payloadMap.get("url"));
        if (StrUtil.isBlank(fileUrl)) {
            throw new IllegalArgumentException("OTA缺少固件下载URL：filepath/fileUrl/url不能为空；没有URL硬件无法下载固件");
        }
        String softwareVersion = firstText(
                payloadMap == null ? null : payloadMap.get("softwareversion"),
                payloadMap == null ? null : payloadMap.get("firmwareVersion"),
                payloadMap == null ? null : payloadMap.get("targetVersion"));
        if (StrUtil.isBlank(softwareVersion)) {
            throw new IllegalArgumentException("OTA缺少目标软件版本：softwareversion/firmwareVersion/targetVersion不能为空");
        }
        String productId = firstText(
                payloadMap == null ? null : payloadMap.get("productId"),
                payloadMap == null ? null : payloadMap.get("targetProductKey"),
                payloadMap == null ? null : payloadMap.get("gatewayProductKey"));
        if (StrUtil.isBlank(productId)) {
            throw new IllegalArgumentException("OTA缺少productId/targetProductKey/gatewayProductKey");
        }
        String hardwareVersion = firstText(
                payloadMap == null ? null : payloadMap.get("hardwareversion"),
                payloadMap == null ? null : payloadMap.get("hardwareVersion"));

        Map<String, Object> ota = new LinkedHashMap<>();
        ota.put("productId", productId);
        ota.put("deviceId", target);
        ota.put("hardwareversion", StrUtil.blankToDefault(hardwareVersion, ""));
        ota.put("filepath", fileUrl);
        ota.put("softwareversion", softwareVersion);
        Object requestedAt = payloadMap == null ? null : payloadMap.get("time");
        ota.put("time", requestedAt instanceof Number ? ((Number) requestedAt).longValue() : System.currentTimeMillis());

        if (!gateway.equals(target)) {
            Integer positionNo = integerValue(payloadMap == null ? null : payloadMap.get("positionNo"));
            if (positionNo == null || positionNo < 1 || positionNo > MAX_F004_DIRECT_LOCK_SLOTS) {
                throw new IllegalArgumentException("子设备OTA必须提供positionNo=1~"
                        + MAX_F004_DIRECT_LOCK_SLOTS + "，实际=" + positionNo);
            }
            ota.put("positionNo", positionNo);
        }

        byte[] bytes = JsonUtils.toJsonString(ota).getBytes(StandardCharsets.UTF_8);
        if (bytes.length > 0xFF) {
            throw new IllegalArgumentException("OTA F1/08 content超过协议1B长度上限255字节，当前=" + bytes.length
                    + "；请缩短固件下载URL，不允许截断filepath");
        }
        return bytes;
    }

    private static Integer integerValue(Object value) {
        if (value == null) return null;
        if (value instanceof Number) return ((Number) value).intValue();
        try { return Integer.parseInt(String.valueOf(value).trim()); } catch (Exception ignored) { return null; }
    }

    private static boolean booleanValue(Object value) {
        if (value instanceof Boolean) return (Boolean) value;
        return value != null && "true".equalsIgnoreCase(String.valueOf(value).trim());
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
        if (bytes.length >= 9 && startsWith(bytes, F004_LOCK_CONFIG_PREFIX)
                && unsigned(bytes[2]) >= 1 && unsigned(bytes[2]) <= MAX_F004_DIRECT_LOCK_SLOTS) {
            ParsedChildContent parsed = new ParsedChildContent();
            int slot = unsigned(bytes[2]);
            parsed.childMac = macToHex(bytes, 3);
            parsed.protocol = String.format("F004%02X+MAC", slot);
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
        return value.matches("^[0-9A-F]{12}$") ? value : null;
    }

    public static byte[] macBytes(String mac) {
        String value = normalizeMac(mac);
        if (value == null || value.length() != 12) {
            throw new IllegalArgumentException("MAC必须是6字节/12位HEX: " + mac);
        }
        return LklHexUtils.fromHex(value);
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
