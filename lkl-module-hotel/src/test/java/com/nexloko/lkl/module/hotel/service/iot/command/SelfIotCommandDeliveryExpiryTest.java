package com.nexloko.lkl.module.hotel.service.iot.command;

import com.nexloko.lkl.framework.common.util.json.JsonUtils;
import com.nexloko.lkl.module.hotel.dal.dataobject.selfiot.SelfIotCommandDO;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/** 对已签发的A4采用临发送时间检查，防止排队后到期仍透传。 */
class SelfIotCommandDeliveryExpiryTest {
    private SelfIotCommandDO command(String action, long validUntil) {
        SelfIotCommandDO command = new SelfIotCommandDO();
        command.setAction(action);
        Map<String, Object> meta = new LinkedHashMap<>();
        meta.put("validUntilUtcSeconds", validUntil);
        Map<String, Object> json = new LinkedHashMap<>();
        json.put("businessMetadata", meta);
        command.setPayloadJson(JsonUtils.toJsonString(json));
        return command;
    }

    @Test
    void a4WithSecondsRemainingIsDenied() {
        assertTrue(SelfIotCommandDeliveryService.isRemoteA4Expiring(
                command("remote_normal_unlock", Instant.now().getEpochSecond() + 2), 3));
    }

    @Test
    void a4WithEnoughTimeIsAllowed() {
        assertFalse(SelfIotCommandDeliveryService.isRemoteA4Expiring(
                command("remote_emergency_unlock", Instant.now().getEpochSecond() + 28), 3));
    }

    @Test
    void malformedSignedPayloadFailsClosed() {
        SelfIotCommandDO command = new SelfIotCommandDO();
        command.setAction("remote_normal_unlock");
        command.setPayloadJson(JsonUtils.toJsonString(Collections.emptyMap()));
        assertTrue(SelfIotCommandDeliveryService.isRemoteA4Expiring(command, 3));
    }

    @Test
    void otherCommandsRemainUnaffected() {
        assertFalse(SelfIotCommandDeliveryService.isRemoteA4Expiring(
                command("bind_child", Instant.now().getEpochSecond() - 100), 3));
    }
}
