package com.nexloko.lkl.module.hotel.service.selfiot.protocol;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class GatewayOtaProtocolVersionCodecTest {

    @Test
    void shouldTreatProtocolVersionAsHexByte() {
        assertEquals(0x25, GatewayOtaProtocolVersionCodec.toProtocolByte("25"));
        assertEquals(0x0A, GatewayOtaProtocolVersionCodec.toProtocolByte("0A"));
        assertEquals(0x25, GatewayOtaProtocolVersionCodec.toProtocolByte("0x25"));
    }

    @Test
    void shouldRejectValuesThatDoNotFitOneByte() {
        assertThrows(IllegalArgumentException.class, () -> GatewayOtaProtocolVersionCodec.toProtocolByte("2234"));
        assertThrows(IllegalArgumentException.class, () -> GatewayOtaProtocolVersionCodec.toProtocolByte("v2.3"));
    }
}
