package com.nexloko.lkl.module.hotel.service.iot.command;

import static com.nexloko.lkl.framework.common.exception.util.ServiceExceptionUtil.exception;

import static com.nexloko.lkl.module.hotel.enums.HotelExceptionErrorCodeConstants.*;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

/**
 * F1/0A 中国区固件专用对时编码。
 * <p>线上的 4B 字段是「真实 UTC Unix 秒 + 8 小时」，不再是标准 Unix epoch。
 * F1/0A 的 content 与所有 0x51 上行帧头均使用此编码；不能修改 commandId/logId
 * 等关联 ID，也不能改变 rawPayloadHex。协议内其他独立时间字段按各自指令定义处理。</p>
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
            throw exception(HOTEL_GATEWAY_CHINA_TIME_SYNC_253);
        }
        return realUtcEpochSeconds + CHINA_OFFSET_SECONDS;
    }

    /** 所有0x51报文头及C2/03回显编码还原为标准UTC，用于时间差/排序。 */
    public static long toUtcSeconds(long wireSeconds) {
        if (wireSeconds < CHINA_OFFSET_SECONDS || wireSeconds > MAX_UNSIGNED_INT32) {
            throw exception(HOTEL_GATEWAY_CHINA_TIME_SYNC_254);
        }
        return wireSeconds - CHINA_OFFSET_SECONDS;
    }

    /**
     * 校验 C2/03 的原始0x51帧头北京时间编码与本次下发值的偏差。
     * 统一协议不再接受旧固件UTC帧头作为本次新协议的成功回执。
     */
    public static boolean matchesEchoHeaderTime(long expectedWireSeconds, long reportedHeaderSeconds, long toleranceSeconds) {
        if (expectedWireSeconds < CHINA_OFFSET_SECONDS || toleranceSeconds < 0) return false;
        return reportedHeaderSeconds >= CHINA_OFFSET_SECONDS
                && reportedHeaderSeconds <= MAX_UNSIGNED_INT32
                && Math.abs(reportedHeaderSeconds - expectedWireSeconds) <= toleranceSeconds;
    }

    /** 返回真实北京时间（有明确 Asia/Shanghai 时区语义），不重复加 8 小时。 */
    public static String formatChinaTime(long wireSeconds) {
        return CHINA_DATE_TIME.format(Instant.ofEpochSecond(toUtcSeconds(wireSeconds)));
    }
}
