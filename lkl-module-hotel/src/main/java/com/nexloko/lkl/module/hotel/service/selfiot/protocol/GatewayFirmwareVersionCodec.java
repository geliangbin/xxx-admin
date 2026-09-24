package com.nexloko.lkl.module.hotel.service.selfiot.protocol;

/**
 * 网关 OTA F1/09 的固件版本 1Byte 编码器。
 *
 * <p>当前硬件协议的 F1/09 content 固定为 1B，版本来源固定使用
 * version.version（版本管理页面“固件版本”），而不是 version.protocol / deviceModel。</p>
 *
 * <p>支持的固件版本写法：</p>
 * <ul>
 *   <li>v2.3 / 2.3 -> 0x23（高 4bit=主版本 2，低 4bit=次版本 3）</li>
 *   <li>v10.2 / 10.2 -> 0xA2</li>
 *   <li>23 / 0x23 -> 0x23（已是 1Byte HEX）</li>
 * </ul>
 *
 * <p>三段版本（例如 v1.2.3）无法无歧义压缩为 1Byte，因此直接拒绝，避免误刷。</p>
 */
public final class GatewayFirmwareVersionCodec {

    private GatewayFirmwareVersionCodec() {
    }

    public static int toFirmwareVersionByte(String firmwareVersion) {
        if (firmwareVersion == null || firmwareVersion.trim().isEmpty()) {
            throw invalid(firmwareVersion);
        }
        String text = firmwareVersion.trim();

        // 明确的 HEX 写法。
        if (text.regionMatches(true, 0, "0x", 0, 2)) {
            String hex = text.substring(2);
            if (!hex.matches("(?i)^[0-9a-f]{1,2}$")) {
                throw invalid(firmwareVersion);
            }
            return Integer.parseInt(hex, 16);
        }

        // 版本管理若直接保存 1Byte HEX（例如 23 / A2），按 HEX 使用。
        if (text.matches("(?i)^[0-9a-f]{2}$")) {
            return Integer.parseInt(text, 16);
        }

        // 常规版本：v2.3 / 2.3 -> 0x23。
        String semantic = text.replaceFirst("(?i)^v", "");
        String[] parts = semantic.split("\\.", -1);
        if (parts.length != 2 || !parts[0].matches("^\\d{1,2}$") || !parts[1].matches("^\\d{1,2}$")) {
            throw invalid(firmwareVersion);
        }
        int major = Integer.parseInt(parts[0]);
        int minor = Integer.parseInt(parts[1]);
        if (major < 0 || major > 0x0F || minor < 0 || minor > 0x0F) {
            throw invalid(firmwareVersion);
        }
        return ((major & 0x0F) << 4) | (minor & 0x0F);
    }

    public static String toFirmwareVersionHex(String firmwareVersion) {
        return String.format("%02X", toFirmwareVersionByte(firmwareVersion));
    }

    /**
     * @deprecated 命名保留用于兼容旧调用；语义已经是“固件版本字节”，不是 protocol。
     */
    @Deprecated
    public static int toProtocolByte(String firmwareVersion) {
        return toFirmwareVersionByte(firmwareVersion);
    }

    /**
     * @deprecated 命名保留用于兼容旧调用；请使用 {@link #toFirmwareVersionHex(String)}。
     */
    @Deprecated
    public static String toProtocolHex(String firmwareVersion) {
        return toFirmwareVersionHex(firmwareVersion);
    }

    private static IllegalArgumentException invalid(String value) {
        return new IllegalArgumentException(
                "网关F1/09要求将固件版本version.version编码为1Byte HEX，例如v2.3->0x23、v10.2->0xA2；" +
                "不支持v1.2.3这类三段版本。当前固件版本=" + value);
    }
}
