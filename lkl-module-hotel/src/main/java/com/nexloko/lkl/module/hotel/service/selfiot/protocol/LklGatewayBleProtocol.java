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

    /** F004 + marker(1B) + MAC(6B)。绑定时 marker=槽位(01~14)，解绑时 marker=00。 */
    public static final byte[] F004_LOCK_CONFIG_PREFIX = new byte[]{(byte) 0xF0, 0x04};
    public static final int F004_UNBIND_MARKER = 0x00;
    public static final int MAX_F004_DIRECT_LOCK_SLOTS = 20;

    /**
     * F0/05 定向搜索从机广播槽位。协议文档明确预留 0x01~0x2A，
     * 且“从机设备”不等同于门锁，文档说明还包含微波模式等设备。
     */
    public static final int MIN_F005_SEARCH_SLOT = 0x01;
    public static final int MAX_F005_SEARCH_SLOT = 0x2A;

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
            // 当前协议约定：解绑 BLE 直连门锁使用 F0/04，content 固定为：
            // 00(1B，表示解绑/删除配置) + 目标门锁真实 MAC(6B)。
            // 这里必须携带具体门锁 MAC，不能再使用“原槽位 + FFFFFFFFFFFF”的旧清槽写法。
            String childMac = firstText(payloadMap == null ? null : payloadMap.get("childMac"),
                    payloadMap == null ? null : payloadMap.get("targetMac"), targetMac);
            return LklGatewayMqttFrameCodec.buildDownlink(gatewayMac, commandId,
                    0xF0, 0x04, concat(new byte[]{(byte) F004_UNBIND_MARKER}, macBytes(childMac)));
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
            return buildBlePassthroughDownlink(gatewayMac, commandId, targetMac, lockCommand);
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
            // 协议 PDF 明确定义：F1/08 是“播报语音”，F1/09 才是“wifi升级对应版本固件”，
            // 且 F1/09 content 长度固定为 1B（固件版本转换字节）。因此禁止继续发送 F1/08 + JSON 的混合帧。
            String gateway = normalizeMac(gatewayMac);
            String target = normalizeMac(firstText(
                    payloadMap == null ? null : payloadMap.get("targetMac"), targetMac));
            if (StrUtil.isBlank(target)) {
                target = gateway;
            }
            if (!gateway.equals(target)) {
                throw new UnsupportedOperationException(
                        "当前协议PDF只定义网关/WIFI主控F1/09 OTA，未定义子设备OTA寻址/透传格式；已禁止误发升级指令");
            }
            byte[] content = buildOtaVersionContent(payloadMap);
            return LklGatewayMqttFrameCodec.buildDownlink(gatewayMac, commandId, 0xF1, 0x09, content);
        }
        throw new IllegalArgumentException("当前action没有默认MQTT协议映射，请在payload中传frameHex，或传cmdTypeHex/cmdSubTypeHex/contentHex: action=" + action);
    }


    /**
     * 构建网关 F3/01 -> 门锁 BLE 透传帧。
     *
     * <p>外层 content 固定为：childMac(6B) + childCommand(NB)。具体门锁命令由上层门锁协议决定，
     * 本方法只负责网关寻址与 MQTT 二进制帧封装。</p>
     */
    public static byte[] buildBlePassthroughDownlink(String gatewayMac, long commandId,
                                                     String childMac, byte[] childCommand) {
        byte[] command = childCommand == null ? new byte[0] : Arrays.copyOf(childCommand, childCommand.length);
        if (command.length == 0) {
            throw new IllegalArgumentException("F3/01门锁透传命令不能为空");
        }
        // MQTT下行 len 为1B，F3/01还要占用6B门锁MAC，因此门锁透传正文最多249B。
        if (command.length > 249) {
            throw new IllegalArgumentException("F3/01门锁透传命令超过249字节，实际=" + command.length);
        }
        return LklGatewayMqttFrameCodec.buildDownlink(
                gatewayMac, commandId, 0xF3, 0x01, concat(macBytes(childMac), command));
    }

    /** F3/01 wire content = 6B lock MAC + 1..249B full lock command. */
    public static void validateBlePassthroughContent(byte[] content) {
        if (content == null || content.length < 7) {
            throw new IllegalArgumentException("F3/01必须包含目标门锁MAC(6B)和完整门锁内部指令，不能只发送MAC");
        }
        if (content.length > 255) {
            throw new IllegalArgumentException("F3/01 content不能超过255字节");
        }
    }

    /**
     * 校验 F0/05 wire content：slot(1B) + subordinateMac(6B)。
     *
     * <p>一个槽位只配置一个从机；多从机需要发送多条独立 F0/05，不能把多个 MAC
     * 拼进同一个 content。这里仅校验协议格式，不要求目标设备必须是门锁，也不要求
     * 目标 MAC 已经入库，因为该指令本身就是“定向搜索广播”。</p>
     */
    public static void validateF005SearchBroadcastContent(byte[] content) {
        if (content == null || content.length != 7) {
            throw new IllegalArgumentException("F0/05 content必须是7字节：1B搜索槽位 + 6B从机MAC，实际="
                    + (content == null ? 0 : content.length) + "B");
        }
        int slot = unsigned(content[0]);
        if (slot < MIN_F005_SEARCH_SLOT || slot > MAX_F005_SEARCH_SLOT) {
            throw new IllegalArgumentException("F0/05搜索槽位必须为01~2A，实际=" + oneByteHex(content[0]));
        }
    }

    public static int f005SearchSlot(byte[] content) {
        validateF005SearchBroadcastContent(content);
        return unsigned(content[0]);
    }

    public static String f005SearchMac(byte[] content) {
        validateF005SearchBroadcastContent(content);
        return macToHex(content, 1);
    }

    /**
     * F004 绑定 content 为 1B 槽位 + 6B MAC。业务侧将一个网关的门锁直连容量扩展为 20，
     * 因而开放槽位 1~20；序号 10~20 仍按单字节数值编码（0A~14），不是 ASCII 十进制。
     * 解绑不再使用槽位作为请求定位字段，而是使用 00 + 目标门锁真实 MAC。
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
     * 构建协议 PDF 定义的 OTA content：F1/09 + 1B 固件版本。
     *
     * <p>这里的 1B 必须来自版本管理的 version.version（页面“固件版本”），
     * 例如 v2.3 -> 0x23。version.protocol 仅作为协议兼容元数据，不再作为 F1/09 content。
     * 固件 URL 仍只保存在 version.url/审计数据中，F1/09 本身不携带 URL。</p>
     */
    private static byte[] buildOtaVersionContent(Map<String, Object> payloadMap) {
        String firmwareVersion = firstText(
                payloadMap == null ? null : payloadMap.get("firmwareVersion"),
                payloadMap == null ? null : payloadMap.get("softwareversion"),
                payloadMap == null ? null : payloadMap.get("version"));
        if (StrUtil.isNotBlank(firmwareVersion)) {
            int versionByte = GatewayFirmwareVersionCodec.toFirmwareVersionByte(firmwareVersion);
            return new byte[]{(byte) (versionByte & 0xFF)};
        }

        throw new IllegalArgumentException("OTA缺少固件版本：F1/09 的 1B content 必须由 version.version 转换，例如 v2.3 -> 0x23");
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
