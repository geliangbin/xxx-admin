package com.nexloko.lkl.module.hotel.service.iot.remote;

import org.junit.jupiter.api.Test;

import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.*;

/** 纯协议回归：A0和A4均使用标准UTC；回包只通过MAC+序号匹配。 */
public class SelfRemoteUnlockProtocolTest {
    private static final String LOCK = "CDC4D63D55E0";
    private static final String HOTEL = "FFFFFFFFFFFF";

    @Test
    void syncA0Is12BytesAndEncodesUtcWithoutPlusEightHours() {
        long utc = 1791880000L;
        byte[] a0 = BleA4UnlockCodec.buildTimeSync(LOCK, HOTEL, 0x123456L, utc);
        assertEquals(12, a0.length);
        assertEquals("A0123456", BleA4UnlockCodec.hex(Arrays.copyOf(a0, 4)));
        assertEquals(String.format("%08X", utc),
                BleA4UnlockCodec.hex(Arrays.copyOfRange(a0, 4, 8)));
        assertNotEquals(String.format("%08X", utc + 28800L),
                BleA4UnlockCodec.hex(Arrays.copyOfRange(a0, 4, 8)));
    }

    @Test
    void a4Is20BytesAndExpiryIsFutureUtc() {
        long utc = 1791880000L;
        byte[] a4 = BleA4UnlockCodec.build(LOCK, HOTEL, 0x123456L, utc, 30, false, 0, 0, 0);
        assertEquals(20, a4.length);
        assertEquals("A4123456", BleA4UnlockCodec.hex(Arrays.copyOf(a4, 4)));
        assertEquals(String.format("%08X", utc + 30), BleA4UnlockCodec.hex(Arrays.copyOfRange(a4, 4, 8)));
        assertEquals(2, a4[15]);
    }

    @Test
    void a4RejectsUnboundedLifetime() {
        assertThrows(RuntimeException.class, () -> BleA4UnlockCodec.build(LOCK, HOTEL, 1, 1791880000L, 31, false, 0, 0, 0));
    }

    @Test
    void b0ReportsE5AndDeviceUtc() {
        String reportedUtc = "6ACDD204";
        String payload = LOCK + "B0A412345600E56420" + reportedUtc + LOCK;
        BleLockReplyCodec.B0 decoded = BleLockReplyCodec.decodeB0(payload, LOCK);
        assertNotNull(decoded);
        assertEquals(0xA4, decoded.getInstruction());
        assertEquals(0x123456L, decoded.getSequence());
        assertEquals(0xE5, decoded.getResultCode());
        assertEquals(Long.parseLong(reportedUtc,16), decoded.getDeviceUtcSeconds());
        assertNull(BleLockReplyCodec.decodeB0(payload, "112233445566"));
    }
}
