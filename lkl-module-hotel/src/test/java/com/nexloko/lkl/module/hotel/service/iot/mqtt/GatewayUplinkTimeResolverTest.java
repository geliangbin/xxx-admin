package com.nexloko.lkl.module.hotel.service.iot.mqtt;

import java.time.Instant;
import java.util.Collections;

/** 独立 javac/java 回归：所有 0x51 时间字段统一北京时间编码。 */
public final class GatewayUplinkTimeResolverTest {
    private static void check(boolean result, String message) {
        if (!result) throw new AssertionError(message);
    }
    public static void main(String[] args) {
        long utc = Instant.parse("2026-10-13T03:34:08Z").getEpochSecond();
        long wire = utc + 28800L;
        for (int type : new int[]{0xC1, 0xC2, 0xC3, 0xC4, 0xC5, 0xCF}) {
            GatewayUplinkTimeResolver.ResolvedTime time = GatewayUplinkTimeResolver.resolve(
                    wire, type, 0x01, Collections.emptyMap());
            check(time.getWireSeconds() == wire, "raw bytes changed");
            check(time.getUtcSeconds() == utc, "UTC decode failed: " + type);
            check("2026-10-13 11:34:08".equals(time.getChinaTime()), "Beijing decode failed");
            check("CHINA_UTC_PLUS_8".equals(time.getTimeEncoding()), "encoding missing");
            check("2026-10-13T03:34:08Z".equals(time.getUtcTime()), "UTC instant failed");
        }
        check(GatewayUplinkTimeResolver.resolve(wire, 0xC2, 0x03, Collections.emptyMap())
                .getUtcSeconds() == utc, "C2 echo should use same header encoding");
        GatewayUplinkTimeResolver.ResolvedTime invalid = GatewayUplinkTimeResolver.resolve(0L, 0xC1, 0x01, null);
        check(invalid.getWireSeconds() == 0L, "invalid original must stay");
        check(invalid.getUtcSeconds() == null && "INVALID_CHINA_UTC_PLUS_8".equals(invalid.getTimeEncoding()),
                "invalid encoding must not create bogus UTC");
        check(GatewayUplinkTimeResolver.resolve(null, 0xC1, 0x01, null).getUtcSeconds() == null,
                "null supported");
        System.out.println("PASS all 0x51 Beijing-encoded headers");
    }
}
