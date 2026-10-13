package com.nexloko.lkl.module.hotel.service.iot.mqtt;

import com.nexloko.lkl.module.hotel.service.iot.command.GatewayChinaTimeSync;

import java.time.Instant;
import java.util.Map;

/**
 * Resolve the device-supplied 0x51 header timestamp without changing wire bytes.
 *
 * <p>Only the F1/0A -> C2/03 echo is known to use UTC+8 encoded seconds.
 * Different firmware revisions return either that encoded value or real UTC in
 * the 0x51 header. Compare with the decoded C2/03 content instead of guessing
 * from the server clock; all other event headers retain their existing UTC
 * assumption until the firmware protocol explicitly specifies otherwise.</p>
 */
public final class GatewayUplinkTimeResolver {
    private static final long ECHO_TOLERANCE_SECONDS = 5L;

    private GatewayUplinkTimeResolver() { }

    public static ResolvedTime resolve(Long headerSeconds, int logType, int logSubType,
                                       Map<String, Object> decoded) {
        if (headerSeconds == null) return new ResolvedTime(null, null, "UNKNOWN");
        long utcSeconds = headerSeconds;
        String encoding = "UTC_ASSUMED";
        if (logType == 0xC2 && logSubType == 0x03 && decoded != null) {
            Object wireValue = decoded.get("wireSeconds");
            if (wireValue instanceof Number) {
                long echoWire = ((Number) wireValue).longValue();
                if (echoWire >= GatewayChinaTimeSync.CHINA_OFFSET_SECONDS
                        && echoWire <= 0xFFFFFFFFL) {
                    long echoUtc = GatewayChinaTimeSync.toUtcSeconds(echoWire);
                    // Prefer the echo's on-wire value if the header is within 5s
                    // of it. The same field may be UTC on older firmware.
                    if (Math.abs(headerSeconds - echoWire) <= ECHO_TOLERANCE_SECONDS) {
                        utcSeconds = GatewayChinaTimeSync.toUtcSeconds(headerSeconds);
                        encoding = "CHINA_UTC_PLUS_8";
                    } else if (Math.abs(headerSeconds - echoUtc) <= ECHO_TOLERANCE_SECONDS) {
                        encoding = "UTC_SECONDS";
                    } else {
                        // Unknown/corrupted header: preserve existing semantics.
                        encoding = "UNCONFIRMED_UTC_ASSUMED";
                    }
                }
            }
        }
        return new ResolvedTime(headerSeconds, utcSeconds, encoding);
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
    }
}
