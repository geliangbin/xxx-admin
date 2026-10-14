package com.nexloko.lkl.module.hotel.service.iot.remote;

import com.nexloko.lkl.module.hotel.service.iot.mqtt.UplinkEventContext;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

public class RemoteUnlockAckRegistryTest {
    private static final String GW = "789F3800000C";
    private static final String LOCK = "CDC4D63D55E0";
    private static final long SEQ = 610L;
    private static final String B0 = LOCK + "B0A0000262C00164106ACF2464" + LOCK;

    private UplinkEventContext b0(String content, String gateway) {
        UplinkEventContext ctx = new UplinkEventContext();
        ctx.setLogType(0xC4);
        ctx.setLogSubType(0x01);
        ctx.setTopicGatewayMacMatched(true);
        ctx.setGatewayMac(gateway);
        ctx.setContentHex(content);
        ctx.setReportTime(LocalDateTime.now());
        return ctx;
    }

    @Test
    void authenticB0WakesOnlyItsOwnPendingSequence() throws Exception {
        RemoteUnlockAckRegistry registry = new RemoteUnlockAckRegistry();
        CompletableFuture<RemoteUnlockAckRegistry.Ack> future = registry.register(GW, LOCK, 0xA0, SEQ);
        CompletableFuture<RemoteUnlockAckRegistry.Ack> different = registry.register(GW, LOCK, 0xA0, SEQ + 1);
        registry.confirmAfterCommit("CMD1", b0(B0, GW));
        assertEquals("CMD1", future.get(1, TimeUnit.SECONDS).getCommandNo());
        assertEquals(SEQ, future.get().getB0().getSequence());
        assertFalse(different.isDone());
        registry.unregister(GW, LOCK, 0xA0, SEQ, future);
        registry.unregister(GW, LOCK, 0xA0, SEQ + 1, different);
    }

    @Test
    void differentGatewayOrBadMacDoesNotWakeWaiter() {
        RemoteUnlockAckRegistry registry = new RemoteUnlockAckRegistry();
        CompletableFuture<RemoteUnlockAckRegistry.Ack> future = registry.register(GW, LOCK, 0xA0, SEQ);
        registry.confirmAfterCommit("CMD1", b0(B0, "789F3800000A"));
        registry.confirmAfterCommit("CMD1", b0("112233445566" + B0.substring(12), GW));
        assertFalse(future.isDone());
        registry.unregister(GW, LOCK, 0xA0, SEQ, future);
    }

    @Test
    void crossInstanceFallbackReadsCommittedB0AndReceiveTime() {
        RemoteUnlockAckRegistry registry = new RemoteUnlockAckRegistry();
        String persisted = "{\"contentHex\":\"" + B0 + "\",\"receiveTime\":1791960165772}";
        RemoteUnlockAckRegistry.Ack restored = registry.fromPersistedCommand("CMD1", persisted, LOCK);
        assertNotNull(restored);
        assertEquals(0xA0, restored.getB0().getInstruction());
        assertEquals(SEQ, restored.getB0().getSequence());
        assertNotNull(restored.getReceivedAt());
        assertNull(registry.fromPersistedCommand("CMD1", persisted, "112233445566"));
    }
}
