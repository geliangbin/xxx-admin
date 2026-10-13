package com.nexloko.lkl.module.hotel.service.iot.command;

import java.time.Instant;

/** 独立 javac/java 可执行的 F1/0A UTC+8 编解码回归测试。 */
public final class GatewayChinaTimeSyncTest {
    private static void check(boolean ok, String message) {
        if (!ok) throw new AssertionError(message);
    }

    public static void main(String[] args) {
        long utc = Instant.parse("2026-10-13T02:00:00Z").getEpochSecond();
        long wire = GatewayChinaTimeSync.toWireSeconds(utc);
        check(wire - utc == 28800L, "真实 UTC +8 小时");
        check(GatewayChinaTimeSync.toUtcSeconds(wire) == utc, "回显还原真实 UTC");
        check(!GatewayChinaTimeSync.matchesEchoHeaderTime(wire, utc + 1, 5), "旧UTC帧头不可按新协议ACK");
        check(GatewayChinaTimeSync.matchesEchoHeaderTime(wire, wire + 1, 5), "本地编码帧头可正常ACK");
        check(!GatewayChinaTimeSync.matchesEchoHeaderTime(wire, utc - 10, 5), "过期帧头不可ACK");
        check(!GatewayChinaTimeSync.matchesEchoHeaderTime(wire, wire + 10, 5), "本地编码超时不可ACK");
        check("2026-10-13 10:00:00".equals(GatewayChinaTimeSync.formatChinaTime(wire)), "北京时间展示不得双加8小时");
        check(GatewayChinaTimeSync.toWireSeconds(0) == 28800, "起始边界");
        check(GatewayChinaTimeSync.toWireSeconds(0xFFFFFFFFL - 28800L) == 0xFFFFFFFFL, "4B结束边界");
        boolean thrown = false;
        try { GatewayChinaTimeSync.toWireSeconds(0xFFFFFFFFL); }
        catch (IllegalArgumentException expected) { thrown = true; }
        check(thrown, "4B越界拒绝");
        System.out.println("PASS F1/0A UTC+8 encoding/decoding cases");
    }
}
