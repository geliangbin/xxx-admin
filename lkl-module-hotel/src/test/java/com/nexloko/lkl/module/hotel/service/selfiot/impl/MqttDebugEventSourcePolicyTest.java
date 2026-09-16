package com.nexloko.lkl.module.hotel.service.selfiot.impl;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MqttDebugEventSourcePolicyTest {

    @Test
    void shouldTreatAckOrCurrentPendingTransportMatchAsCommandResponse() {
        assertTrue(MqttDebugEventSourcePolicy.isCommandResponse(true, null, false));
        assertTrue(MqttDebugEventSourcePolicy.isCommandResponse(false, "CMD-1", false));
        assertTrue(MqttDebugEventSourcePolicy.isCommandResponse(false, null, true));
    }

    @Test
    void shouldKeepUnrelatedGatewayPushAsDeviceReport() {
        assertFalse(MqttDebugEventSourcePolicy.isCommandResponse(false, null, false));
        assertFalse(MqttDebugEventSourcePolicy.isCommandResponse(null, " ", false));
    }
}
