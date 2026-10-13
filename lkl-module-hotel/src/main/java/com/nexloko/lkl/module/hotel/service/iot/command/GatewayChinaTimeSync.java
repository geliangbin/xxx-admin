package com.nexloko.lkl.module.hotel.service.iot.command;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

/**
 * F1/0A 中国区固件专用对时编码。
 * <p>线上的 4B 字段是「真实 UTC Unix 秒 + 8 小时」，不再是标准 Unix epoch。
 * 只对 F1/0A 和 C2/03 使用；不要修改 commandId、日志事件时间或其它 UTC 字段。
 * 这要求网关固件按“本地墙上时间”直接使用该字段；若固件按标准 Unix 时间戳
 * 进行 +8 时区换算，则必须撤回此兼容策略，否则会多 8 小时。</p>
 */
public final class GatewayChinaTimeSync {
    public static final long CHINA_OFFSET_SECONDS = 8L * 60 * 60;
    private static final long MAX_UNSIGNED_INT32 = 0xFFFFFFFFL;
    private static final DateTimeFormatter CHINA_DATE_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")
            .withZone(ZoneId.of("Asia/Shanghai"));

    private GatewayChinaTimeSync() { }

    /** 从真实 UTC Unix 秒转换为固件兼容的 4B 无符号编码值。 */
    public static long toWireSeconds(long realUtcEpochSeconds) {
        if (realUtcEpochSeconds < 0 || realUtcEpochSeconds > MAX_UNSIGNED_INT32 - CHINA_OFFSET_SECONDS) {
            throw new IllegalArgumentException("F1/0A 中国时间编码超出 4B 无符号范围");
        }
        return realUtcEpochSeconds + CHINA_OFFSET_SECONDS;
    }

    /** C2/03 回显解码后还原真实 UTC Unix 秒，用于日志和数据持久化。 */
    public static long toUtcSeconds(long wireSeconds) {
        if (wireSeconds < CHINA_OFFSET_SECONDS || wireSeconds > MAX_UNSIGNED_INT32) {
            throw new IllegalArgumentException("F1/0A/C2/03 中国时间编码不合法");
        }
        return wireSeconds - CHINA_OFFSET_SECONDS;
    }

    /**
     * 判断对时回执的 0x51 帧头时间是否在合理的对时窗口中。
     * 固件版本可能在回执时上报标准 UTC 秒，也可能直接上报 UTC+8 本地编码；
     * 两种值只用于这条 F1/0A ACK 的时间合理性校验，其他上行事件不更改时间基准。
     */
    public static boolean matchesEchoHeaderTime(long expectedWireSeconds, long reportedHeaderSeconds, long toleranceSeconds) {
        if (expectedWireSeconds < CHINA_OFFSET_SECONDS || toleranceSeconds < 0) return false;
        long realUtcSeconds = toUtcSeconds(expectedWireSeconds);
        return Math.abs(reportedHeaderSeconds - realUtcSeconds) <= toleranceSeconds
                || Math.abs(reportedHeaderSeconds - expectedWireSeconds) <= toleranceSeconds;
    }

    /** 返回真实北京时间（有明确 Asia/Shanghai 时区语义），不重复加 8 小时。 */
    public static String formatChinaTime(long wireSeconds) {
        return CHINA_DATE_TIME.format(Instant.ofEpochSecond(toUtcSeconds(wireSeconds)));
    }
}
