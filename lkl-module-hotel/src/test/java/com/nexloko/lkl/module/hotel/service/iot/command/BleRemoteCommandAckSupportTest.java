package com.nexloko.lkl.module.hotel.service.iot.command;

import com.nexloko.lkl.framework.common.util.json.JsonUtils;
import com.nexloko.lkl.module.hotel.dal.dataobject.selfiot.SelfIotCommandDO;
import com.nexloko.lkl.module.hotel.service.iot.mqtt.UplinkEventContext;
import com.nexloko.lkl.module.hotel.service.iot.remote.BleLockReplyCodec;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/** 对实机 2026-10-14 C4/01 B0 数据回归；logId 故意与下行ID不相同。 */
class BleRemoteCommandAckSupportTest {
    private static final String GATEWAY = "789F3800000C";
    private static final String LOCK = "CDC4D63D55E0";
    private static final LocalDateTime NOW = LocalDateTime.now();

    private SelfIotCommandDO command(String action, long sequence) {
        SelfIotCommandDO command = new SelfIotCommandDO();
        command.setGatewayMac(GATEWAY);
        command.setDeviceMac(LOCK);
        command.setAction(action);
        command.setCreateTime(NOW.minusSeconds(3));
        command.setExpireTime(NOW.plusSeconds(24));
        Map<String, Object> metadata = new LinkedHashMap<>();
        metadata.put("bleSequence", sequence);
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("cmdType", "F3");
        payload.put("cmdSubType", "01");
        payload.put("contentHex", LOCK
                + ("remote_unlock_sync_clock".equals(action) ? "A0" : "A4")
                + String.format("%06X", sequence)
                + "00".repeat("remote_unlock_sync_clock".equals(action) ? 8 : 16));
        payload.put("businessMetadata", metadata);
        command.setPayloadJson(JsonUtils.toJsonString(payload));
        return command;
    }

    private UplinkEventContext event(String data) {
        UplinkEventContext context = new UplinkEventContext();
        context.setGatewayMac(GATEWAY);
        context.setTopicGatewayMacMatched(true);
        context.setLogType(0xC4);
        context.setLogSubType(0x01);
        context.setLogId(0x933L); // 不等于 A4 下行 0x155
        context.setContentHex(LOCK + data);
        context.setReportTime(NOW);
        return context;
    }

    @Test
    void realA4B0SuccessMatchesBySequenceNotIndependentGatewayLogId() {
        SelfIotCommandDO command = command("remote_normal_unlock", 401);
        UplinkEventContext event = event("B0A4000191C00164106ACEDC61" + LOCK);
        assertTrue(BleRemoteCommandAckSupport.matches(command, event));
        assertEquals("BLE_A4_01", BleRemoteCommandAckSupport.resultCode(
                BleRemoteCommandAckSupport.extractB0(event)));
        assertEquals(CommandAckPolicyResolver.ACK_MODE_STRICT,
                new CommandAckPolicyResolver().resolveAckMode(command));
        assertTrue(new CommandAckPolicyResolver().matchesExpectedAck(command, event));
    }

    @Test
    void realA0B0MatchesOnlySyncActionAndSequence() {
        UplinkEventContext event = event("B0A0000190C00164106ACEDC61" + LOCK);
        assertTrue(BleRemoteCommandAckSupport.matches(command("remote_unlock_sync_clock", 400), event));
        assertFalse(BleRemoteCommandAckSupport.matches(command("remote_normal_unlock", 400), event));
        assertFalse(BleRemoteCommandAckSupport.matches(command("remote_unlock_sync_clock", 401), event));
    }

    @Test
    void rejectsWrongLockAndOldOrFutureEvent() {
        SelfIotCommandDO command = command("remote_normal_unlock", 401);
        UplinkEventContext event = event("B0A4000191C00164106ACEDC61" + LOCK);
        command.setDeviceMac("112233445566");
        assertFalse(BleRemoteCommandAckSupport.matches(command, event));
        command.setDeviceMac(LOCK);
        event.setReportTime(NOW.minusMinutes(5));
        assertFalse(BleRemoteCommandAckSupport.matches(command, event));
        event.setReportTime(NOW.plusMinutes(2));
        assertFalse(BleRemoteCommandAckSupport.matches(command, event));
        event.setReportTime(NOW);
        event.setTopicGatewayMacMatched(false);
        assertFalse(BleRemoteCommandAckSupport.matches(command, event));
    }

    @Test
    void b1IsNotB0AndE5IsNotSuccess() {
        assertNull(BleRemoteCommandAckSupport.extractB0(event(
                "B16ACEDC6100094CFF0101801468150000019101")));
        UplinkEventContext expiry = event("B0A4000191C0E564106ACEDC61" + LOCK);
        BleLockReplyCodec.B0 b0 = BleRemoteCommandAckSupport.extractB0(expiry);
        assertNotNull(b0);
        assertEquals("BLE_A4_E5", BleRemoteCommandAckSupport.resultCode(b0));
        assertNotEquals(1, b0.getResultCode());
    }
}
