package com.nexloko.lkl.module.hotel.service.selfiot.impl;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MqttDebugEventSourcePolicyTest {

    @Test
    void shouldTreatAckOrRelatedTransportMatchAsCommandResponse() {
        assertTrue(MqttDebugEventSourcePolicy.isCommandResponse(true, null, false));
        assertTrue(MqttDebugEventSourcePolicy.isCommandResponse(false, "CMD-1", false));
        assertTrue(MqttDebugEventSourcePolicy.isCommandResponse(false, null, true));
    }

    @Test
    void shouldKeepCompletedReadbackCommandRelatedToDebugEvent() {
        assertTrue(MqttDebugEventSourcePolicy.isDebugRelatedCommandStatus(0));
        assertTrue(MqttDebugEventSourcePolicy.isDebugRelatedCommandStatus(1));
        assertTrue(MqttDebugEventSourcePolicy.isDebugRelatedCommandStatus(2));
        assertFalse(MqttDebugEventSourcePolicy.isDebugRelatedCommandStatus(3));
        assertFalse(MqttDebugEventSourcePolicy.isDebugRelatedCommandStatus(4));
        assertFalse(MqttDebugEventSourcePolicy.isDebugRelatedCommandStatus(null));
    }

    @Test
    void shouldKeepUnrelatedGatewayPushAsDeviceReport() {
        assertFalse(MqttDebugEventSourcePolicy.isCommandResponse(false, null, false));
        assertFalse(MqttDebugEventSourcePolicy.isCommandResponse(null, " ", false));
    }
}
