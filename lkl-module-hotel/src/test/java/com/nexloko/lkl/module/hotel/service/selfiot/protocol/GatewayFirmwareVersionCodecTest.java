package com.nexloko.lkl.module.hotel.service.selfiot.protocol;

/** F1/09 固件版本 -> 1Byte HEX 编码回归测试。 */
public final class GatewayFirmwareVersionCodecTest {

    private static int count;

    private static void check(boolean value, String message) {
        count++;
        if (!value) throw new AssertionError("case " + count + ": " + message);
    }

    private static void expectInvalid(String version) {
        count++;
        try {
            GatewayFirmwareVersionCodec.toFirmwareVersionByte(version);
            throw new AssertionError("case " + count + ": 应拒绝非法固件版本 " + version);
        } catch (IllegalArgumentException expected) {
            // expected
        }
    }

    public static void main(String[] args) {
        check(GatewayFirmwareVersionCodec.toFirmwareVersionByte("v2.3") == 0x23, "v2.3 -> 0x23");
        check(GatewayFirmwareVersionCodec.toFirmwareVersionByte("2.3") == 0x23, "2.3 -> 0x23");
        check(GatewayFirmwareVersionCodec.toFirmwareVersionByte("v10.2") == 0xA2, "v10.2 -> 0xA2");
        check("23".equals(GatewayFirmwareVersionCodec.toFirmwareVersionHex("v2.3")), "v2.3 -> HEX 23");
        check(GatewayFirmwareVersionCodec.toFirmwareVersionByte("0x23") == 0x23, "显式0x23直通");
        check(GatewayFirmwareVersionCodec.toFirmwareVersionByte("23") == 0x23, "两位HEX 23直通");
        expectInvalid("v1.2.3");
        expectInvalid("v16.0");
        expectInvalid("");
        System.out.println("PASS " + count + " F1/09 firmware version codec checks");
    }
}
