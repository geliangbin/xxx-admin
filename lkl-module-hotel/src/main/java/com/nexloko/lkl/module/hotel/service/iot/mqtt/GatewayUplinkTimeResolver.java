package com.nexloko.lkl.module.hotel.service.iot.mqtt;

import com.nexloko.lkl.module.hotel.service.iot.command.GatewayChinaTimeSync;

import java.time.Instant;
import java.util.Map;

/**
 * 中国区固件协议：所有 0x51 上行帧头 4B 时间均为 UTC Unix 秒 + 28800。
 * 原始 4B 不变，仅解码后还原真正 UTC，用于漂移检测/排序；业务展示统一北京时间。
 * 不根据回显、服务器接收时间或命令类型猜测时区。
 */
public final class GatewayUplinkTimeResolver {
    private GatewayUplinkTimeResolver() { }

    public static ResolvedTime resolve(Long headerSeconds, int logType, int logSubType,
                                       Map<String, Object> decoded) {
        if (headerSeconds == null) return new ResolvedTime(null, null, "UNKNOWN");
        try {
            long utc = GatewayChinaTimeSync.toUtcSeconds(headerSeconds);
            return new ResolvedTime(headerSeconds, utc, "CHINA_UTC_PLUS_8");
        } catch (IllegalArgumentException invalidWireTime) {
            // 不伪造 UTC。真实设备时间坏了时让业务用服务器接收时间兜底。
            return new ResolvedTime(headerSeconds, null, "INVALID_CHINA_UTC_PLUS_8");
        }
    }

    public static final class ResolvedTime {
        private final Long wireSeconds;
        private final Long utcSeconds;
        private final String timeEncoding;

        private ResolvedTime(Long wireSeconds, Long utcSeconds, String timeEncoding) {
            this.wireSeconds = wireSeconds;
            this.utcSeconds = utcSeconds;
            this.timeEncoding = timeEncoding;
        }

        public Long getWireSeconds() { return wireSeconds; }
        public Long getUtcSeconds() { return utcSeconds; }
        public String getTimeEncoding() { return timeEncoding; }
        public String getUtcTime() {
            return utcSeconds == null ? null : Instant.ofEpochSecond(utcSeconds).toString();
        }
        public String getChinaTime() {
            return utcSeconds == null ? null : GatewayChinaTimeSync.formatChinaTime(wireSeconds);
        }
    }
}
