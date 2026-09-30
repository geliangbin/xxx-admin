package com.nexloko.lkl.module.hotel.service.selfiot.protocol;

import com.nexloko.lkl.framework.iot.core.util.LklHexUtils;

/** F0/05 多从机搜索配置协议边界回归测试。 */
public final class LklGatewayBleProtocolF005Test {

    private static int count;

    private static void check(boolean value, String message) {
        count++;
        if (!value) throw new AssertionError("case " + count + ": " + message);
    }

    private static void expectIllegal(String hex, String message) {
        count++;
        try {
            LklGatewayBleProtocol.validateF005SearchBroadcastContent(LklHexUtils.fromHex(hex));
            throw new AssertionError("case " + count + ": " + message);
        } catch (IllegalArgumentException expected) {
            // expected
        }
    }

    public static void main(String[] args) {
        byte[] first = LklHexUtils.fromHex("01CDC4D63D55E0");
        LklGatewayBleProtocol.validateF005SearchBroadcastContent(first);
        check(LklGatewayBleProtocol.f005SearchSlot(first) == 1, "01 应解析为第1搜索槽位");
        check("CDC4D63D55E0".equals(LklGatewayBleProtocol.f005SearchMac(first)), "应解析完整6B从机MAC");

        byte[] last = LklHexUtils.fromHex("2A112233445566");
        LklGatewayBleProtocol.validateF005SearchBroadcastContent(last);
        check(LklGatewayBleProtocol.f005SearchSlot(last) == 0x2A, "2A 应允许作为最大搜索槽位");
        check("112233445566".equals(LklGatewayBleProtocol.f005SearchMac(last)), "2A槽位仍应解析目标MAC");

        expectIllegal("00CDC4D63D55E0", "00 不属于协议允许的搜索槽位");
        expectIllegal("2BCDC4D63D55E0", "2B 超出协议 01~2A 范围");
        expectIllegal("01CDC4D63D55", "F0/05 必须严格7B，不能少于6B MAC");
        expectIllegal("01CDC4D63D55E0AA", "F0/05 一个content只能配置一个从机，不能拼接额外字节");

        System.out.println("PASS " + count + " F0/05 protocol checks");
    }
}
