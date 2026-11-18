package com.nexloko.lkl.module.hotel.service.iot.mqtt;

import static com.nexloko.lkl.framework.common.exception.util.ServiceExceptionUtil.exception;

import static com.nexloko.lkl.module.hotel.enums.HotelExceptionErrorCodeConstants.*;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Arrays;
import java.util.Locale;

/** Pure byte-level parser. C4/01 content = 6-byte child MAC + validated B-series lock frames. */
public final class GatewayBleLockLogDecoder {
    private static final ZoneId CHINA = ZoneId.of("Asia/Shanghai");
    private GatewayBleLockLogDecoder() {}

    public static Parsed decode(String contentHex) {
        if (contentHex == null || !contentHex.matches("(?i)[0-9a-f]+") || (contentHex.length() & 1) != 0)
            throw exception(HOTEL_GATEWAY_BLE_LOCK_LOG_DECODER_228);
        byte[] bytes = fromHex(contentHex);
        if (bytes.length < 7) throw exception(HOTEL_GATEWAY_BLE_LOCK_LOG_DECODER_229);
        String lockMac = hex(Arrays.copyOfRange(bytes, 0, 6));
        byte[] ble = Arrays.copyOfRange(bytes, 6, bytes.length);
        int type = ble[0] & 255;
        if (type == 0xB0) {
            if (ble.length != 19) throw exception(HOTEL_GATEWAY_BLE_LOCK_LOG_DECODER_230, ble.length);
            if (!hex(Arrays.copyOfRange(ble, 13, 19)).equals(lockMac))
                throw exception(HOTEL_GATEWAY_BLE_LOCK_LOG_DECODER_231);
            return new Parsed(lockMac, "B0", hex(ble), ble[1] & 255, unsigned24(ble, 2),
                    ble[6] & 255, ble[5] & 255, ble[7] & 255, ble[8] & 255,
                    utcTime(ble, 9), -1, -1, -1, -1, -1, "");
        }
        if (type == 0xB1) {
            if (ble.length != 20) throw exception(HOTEL_GATEWAY_BLE_LOCK_LOG_DECODER_232, ble.length);
            return new Parsed(lockMac, "B1", hex(ble), -1, unsigned24(ble, 5),
                    ble[19] & 255, -1, -1, -1, utcTime(ble, 1),
                    ble[8] & 255, ble[14] & 255, ble[9] & 255, ble[10] & 255,
                    unsigned24(ble, 11), hex(Arrays.copyOfRange(ble, 15, 19)));
        }
        // B2 echoes the A2 command sequence. B3's stored credential sequence is not a reply key.
        if ((type == 0xB2 && ble.length == 16) || (type == 0xB3 && ble.length == 20)) {
            return new Parsed(lockMac, type == 0xB2 ? "B2" : "B3", hex(ble), -1, -1,
                    -1, -1, -1, -1, null, -1, -1, -1, -1, -1, "");
        }
        // Vendor-specific uplinks remain handled by the existing gateway event path.
        return null;
    }

    private static byte[] fromHex(String hex) {
        byte[] out = new byte[hex.length() / 2];
        for (int i = 0; i < out.length; i++) out[i] = (byte) Integer.parseInt(hex.substring(2*i, 2*i+2), 16);
        return out;
    }
    private static String hex(byte[] bytes) {
        StringBuilder sb = new StringBuilder(bytes.length * 2);
        for (byte b : bytes) sb.append(String.format(Locale.ROOT, "%02X", b & 255));
        return sb.toString();
    }
    private static int unsigned24(byte[] data, int offset) {
        return (data[offset] & 255) << 16 | (data[offset + 1] & 255) << 8 | data[offset + 2] & 255;
    }
    private static LocalDateTime utcTime(byte[] bytes, int offset) {
        long seconds = (long)(bytes[offset] & 255) << 24 |
                (long)(bytes[offset + 1] & 255) << 16 |
                (long)(bytes[offset + 2] & 255) << 8 | (bytes[offset + 3] & 255);
        if (seconds == 0L) return null;
        LocalDateTime result = LocalDateTime.ofInstant(Instant.ofEpochSecond(seconds), CHINA);
        // For corrupt/unset lock clocks, retain receive time instead.
        return result.getYear() < 2020 || result.getYear() > 2100 ? null : result;
    }

    public static final class Parsed {
        public final String lockMac, cmd, rawBleHex, credentialHex;
        public final int instruction, sequence, resultCode, dataSource, battery, version;
        public final LocalDateTime eventTime;
        public final int physicalMode, operationMode, building, floor, roomNumber;
        Parsed(String lockMac, String cmd, String rawBleHex, int instruction, int sequence,
               int resultCode, int dataSource, int battery, int version, LocalDateTime eventTime,
               int physicalMode, int operationMode, int building, int floor, int roomNumber, String credentialHex) {
            this.lockMac=lockMac;this.cmd=cmd;this.rawBleHex=rawBleHex;this.instruction=instruction;
            this.sequence=sequence;this.resultCode=resultCode;this.dataSource=dataSource;
            this.battery=battery;this.version=version;this.eventTime=eventTime;
            this.physicalMode=physicalMode;this.operationMode=operationMode;this.building=building;
            this.floor=floor;this.roomNumber=roomNumber;this.credentialHex=credentialHex;
        }
        public String resultHex() { return String.format(Locale.ROOT, "%02X", resultCode); }
    }
}
