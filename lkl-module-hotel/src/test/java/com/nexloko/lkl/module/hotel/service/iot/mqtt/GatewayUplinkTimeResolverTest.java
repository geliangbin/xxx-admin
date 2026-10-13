package com.nexloko.lkl.module.hotel.service.iot.mqtt;

import java.time.Instant;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/** No Spring dependency: javac/java can run this regression suite directly. */
public final class GatewayUplinkTimeResolverTest {
    private static void check(boolean result, String message) {
        if (!result) throw new AssertionError(message);
    }
    public static void main(String[] args) {
        long utc = Instant.parse("2026-10-13T03:34:08Z").getEpochSecond();
        long wire = utc + 28800L;
        Map<String, Object> echo = new LinkedHashMap<>();
        echo.put("wireSeconds", wire);
        echo.put("timeEncoding", "CHINA_UTC_PLUS_8");
        GatewayUplinkTimeResolver.ResolvedTime china = GatewayUplinkTimeResolver.resolve(wire, 0xC2, 0x03, echo);
        check(china.getWireSeconds() == wire, "raw 0x51 timestamp must be preserved");
        check(china.getUtcSeconds() == utc, "China echo header must normalize to real UTC");
        check("2026-10-13T03:34:08Z".equals(china.getUtcTime()), "UTC string must retain Z semantics");
        check("CHINA_UTC_PLUS_8".equals(china.getTimeEncoding()), "encoding marker");
        GatewayUplinkTimeResolver.ResolvedTime standard = GatewayUplinkTimeResolver.resolve(utc, 0xC2, 0x03, echo);
        check(standard.getUtcSeconds() == utc, "legacy UTC header must not be double corrected");
        check("UTC_SECONDS".equals(standard.getTimeEncoding()), "UTC mode");
        GatewayUplinkTimeResolver.ResolvedTime heartbeat = GatewayUplinkTimeResolver.resolve(wire, 0xC1, 0x01, echo);
        check(heartbeat.getUtcSeconds() == wire, "heartbeat must not be changed implicitly");
        GatewayUplinkTimeResolver.ResolvedTime invalid = GatewayUplinkTimeResolver.resolve(wire+10000L, 0xC2, 0x03, echo);
        check(invalid.getUtcSeconds() == wire+10000L, "mismatched C2 header must not guess offset");
        check("UNCONFIRMED_UTC_ASSUMED".equals(invalid.getTimeEncoding()), "ambiguous marker");
        check(GatewayUplinkTimeResolver.resolve(null, 0xC2, 0x03, Collections.emptyMap()).getUtcSeconds() == null,
                "null timestamp supported");
        System.out.println("PASS GatewayUplinkTimeResolver C2/03 time normalization checks");
    }
}
