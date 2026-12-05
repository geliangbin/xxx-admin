package com.nexloko.lkl.module.hotel.service.selfiot.protocol;

/**
 * 旧版网关 OTA protocol 编码器。
 *
 * <p>版本来源固定为 version.protocol（版本管理页面“协议版本”），不是 version.version。
 * 协议字段按十六进制字节解释：25 -> 0x25，0A -> 0x0A，0x25 -> 0x25。</p>
 */
@Deprecated
public final class GatewayOtaProtocolVersionCodec {

    private GatewayOtaProtocolVersionCodec() {
    }

    public static int toProtocolByte(String protocolVersion) {
        if (protocolVersion == null) {
            throw invalid(null);
        }
        String text = protocolVersion.trim();
        if (text.isEmpty()) {
            throw invalid(protocolVersion);
        }
        if (text.regionMatches(true, 0, "0x", 0, 2)) {
            text = text.substring(2);
        }
        if (!text.matches("(?i)^[0-9a-f]{1,2}$")) {
            throw invalid(protocolVersion);
        }
        return Integer.parseInt(text, 16);
    }

    private static IllegalArgumentException invalid(String value) {
        return new IllegalArgumentException(
                "旧版protocol编码要求1字节HEX；新版F1/09已改为使用version.version固件版本编码，" +
                "例如25表示0x25、0A表示0x0A。当前协议版本=" + value);
    }
}
