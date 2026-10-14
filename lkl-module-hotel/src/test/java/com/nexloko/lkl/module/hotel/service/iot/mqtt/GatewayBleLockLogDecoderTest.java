package com.nexloko.lkl.module.hotel.service.iot.mqtt;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class GatewayBleLockLogDecoderTest {
    static final String LOCK = "CDC4D63D55E0";
    // B0(19B): B0+A4+sequence(000043)+source(00)+E3+power(64)+version(20)+utc(6ACDD204)+lockMac
    static final String B0_FAILED = LOCK + "B0A400004300E364206ACDD204" + LOCK;
    // B1(20B): B1+UTC(6ACDD204)+record(000043)+physical(01)+building(01)+floor(07)
    //            +room(0002C2=706)+operation(18)+credential(00000043)+result(01)
    static final String B1_SUCCESS = LOCK + "B16ACDD2040000430101070002C2180000004301";

    @Test void b0FailureIsStoredAsFailure() {
        GatewayBleLockLogDecoder.Parsed p = GatewayBleLockLogDecoder.decode(B0_FAILED);
        assertNotNull(p);
        assertEquals("B0", p.cmd);
        assertEquals(0xA4, p.instruction);
        assertEquals(0x43, p.sequence);
        assertEquals("E3", p.resultHex());
        assertEquals(100, p.battery);
        assertEquals(LOCK, p.lockMac);
    }

    @Test void b1IsSeparatePhysicalLogNotB0Acknowledgement() {
        GatewayBleLockLogDecoder.Parsed p = GatewayBleLockLogDecoder.decode(B1_SUCCESS);
        assertNotNull(p);
        assertEquals("B1", p.cmd);
        assertEquals(0x01, p.physicalMode);
        assertEquals(0x18, p.operationMode);
        assertEquals(706, p.roomNumber);
        assertEquals(1, p.resultCode);
        assertEquals("00000043", p.credentialHex);
    }

    @Test void doNotMisassociateWrongMacOrTruncatedFrame() {
        assertThrows(IllegalArgumentException.class,
                () -> GatewayBleLockLogDecoder.decode("FFFFFFFFFFFF" + B0_FAILED.substring(12)));
        assertThrows(IllegalArgumentException.class,
                () -> GatewayBleLockLogDecoder.decode(LOCK + "B1"));
        assertNull(GatewayBleLockLogDecoder.decode(LOCK + "B2"));
    }

    /** Hardware payloads captured 2026-10-13 15:16; validates 1 B0 + 3 B1 frames. */
    @Test void realHardwareFramesAreDecodedWithoutLosingBusinessFields() {
        String[] frames = {
                LOCK + "B16ACDDAEA0008DF0E0101801468FFFFFFFFFF01",
                LOCK + "B16ACDDAEA0008E0FF0101801468150000009401",
                LOCK + "B0A4000094C00164106ACDDAEA" + LOCK,
                LOCK + "B16ACDDAF40008E10C0101801468FFFFFFFFFF01"
        };
        int ack = 0, physical = 0;
        for (String frame : frames) {
            GatewayBleLockLogDecoder.Parsed p = GatewayBleLockLogDecoder.decode(frame);
            assertNotNull(p);
            assertEquals(LOCK, p.lockMac);
            assertEquals("01", p.resultHex());
            if ("B0".equals(p.cmd)) {
                ack++;
                assertEquals(0xA4, p.instruction);
                assertEquals(0x94, p.sequence);
            } else if ("B1".equals(p.cmd)) {
                physical++;
                assertNotNull(p.eventTime);
            }
        }
        assertEquals(1, ack);
        assertEquals(3, physical);
    }
}
