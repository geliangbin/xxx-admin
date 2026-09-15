package com.nexloko.lkl.module.hotel.service.selfiot.protocol;

/**
 * @deprecated v5 的错误兼容类。网关 OTA 不能从固件展示版本 version.version 推导 F1/09 content。
 * 请使用 {@link GatewayOtaProtocolVersionCodec}，并传入 version.protocol。
 */
@Deprecated
public final class GatewayFirmwareVersionCodec {

    private GatewayFirmwareVersionCodec() {
    }

    public static int toProtocolByte(String ignoredFirmwareVersion) {
        throw new UnsupportedOperationException(
                "GatewayFirmwareVersionCodec 已废弃：F1/09 必须直接使用 version.protocol（协议版本），不能从 version.version 推导");
    }

    public static String toProtocolHex(String ignoredFirmwareVersion) {
        throw new UnsupportedOperationException(
                "GatewayFirmwareVersionCodec 已废弃：F1/09 必须直接使用 version.protocol（协议版本），不能从 version.version 推导");
    }
}
