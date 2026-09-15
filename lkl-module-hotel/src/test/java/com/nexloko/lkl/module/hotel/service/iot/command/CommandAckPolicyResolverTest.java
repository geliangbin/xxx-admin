package com.nexloko.lkl.module.hotel.service.iot.command;

import com.nexloko.lkl.framework.common.util.json.JsonUtils;
import com.nexloko.lkl.framework.iot.core.protocol.LklGatewayMqttFrameCodec;
import com.nexloko.lkl.framework.iot.core.util.LklHexUtils;
import com.nexloko.lkl.module.hotel.dal.dataobject.selfiot.SelfIotCommandDO;
import com.nexloko.lkl.module.hotel.service.iot.mqtt.LklGatewayUplinkContentParser;
import com.nexloko.lkl.module.hotel.service.iot.mqtt.UplinkEventContext;
import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CommandAckPolicyResolverTest {

    private static final String GATEWAY = "ED9DB319AEFE";
    private static final long ID = 0xBE0D6ED4L;
    private final CommandAckPolicyResolver resolver = new CommandAckPolicyResolver();

    @Test
    void f202ShouldStrictMatchC302WithSameRequestedConfig() {
        SelfIotCommandDO command = command(0xF2, 0x02, "F001");
        UplinkEventContext context = context(0xC3, 0x02, "F001076E65786C6F6B6F");
        assertEquals(CommandAckPolicyResolver.ACK_MODE_STRICT, resolver.resolveAckMode(command));
        assertTrue(resolver.matchesExpectedAck(command, context));
    }

    @Test
    void f001MustNotTreatC302AsDirectAck() {
        SelfIotCommandDO command = command(0xF0, 0x01, "6E65786C6F6B6F");
        UplinkEventContext context = context(0xC3, 0x02, "F001076E65786C6F6B6F");
        assertEquals(CommandAckPolicyResolver.ACK_MODE_READBACK, resolver.resolveAckMode(command));
        assertFalse(resolver.waitsForTerminalAck(resolver.resolveAckMode(command)));
        assertFalse(resolver.matchesExpectedAck(command, context));
    }

    @Test
    void f301ShouldAlsoValidateLockMacForC401() {
        SelfIotCommandDO command = command(0xF3, 0x01, "DB74B85F30D6A001");
        assertTrue(resolver.matchesExpectedAck(command, context(0xC4, 0x01, "DB74B85F30D6B001")));
        assertFalse(resolver.matchesExpectedAck(command, context(0xC4, 0x01, "EE13BCE17727B001")));
    }

    @Test
    void bindF004ShouldMatchChildMacAndSlotNotEventLogId() {
        SelfIotCommandDO command = command(0xF0, 0x04, "03EE13BCE17727");
        command.setAction("bind_child");
        command.setDeviceMac("EE13BCE17727");

        UplinkEventContext ok = context(0xC5, 0x01, "F00403EE13BCE1772701");
        ok.setLogId(12L); // 实机异步C5 logId可与下行commandId不同
        assertTrue(resolver.matchesExpectedAck(command, ok));
        assertFalse(resolver.matchesExpectedAck(command, context(0xC5, 0x01, "F00404EE13BCE1772701")));
    }

    @Test
    void unbindF004ShouldAcceptStrictC302ClearReadbackOrC502Disconnect() {
        SelfIotCommandDO command = command(0xF0, 0x04, "03FFFFFFFFFFFF");
        command.setAction("unbind_child");
        command.setDeviceMac("EE13BCE17727");

        UplinkEventContext c302ClearReadback = context(0xC3, 0x02, "F0040703FFFFFFFFFFFF");
        assertTrue(resolver.matchesExpectedAck(command, c302ClearReadback));
        assertFalse(resolver.isProgressEvent(command, c302ClearReadback));

        UplinkEventContext c502RealMac = context(0xC5, 0x02, "F00403EE13BCE1772700");
        assertTrue(resolver.matchesExpectedAck(command, c502RealMac));
        assertFalse(resolver.isProgressEvent(command, c502RealMac));
        assertTrue(resolver.matchesExpectedAck(command, context(0xC5, 0x02, "F00403FFFFFFFFFFFF00")));
        assertFalse(resolver.matchesExpectedAck(command, context(0xC5, 0x02, "F00404EE13BCE1772700")));
        assertFalse(resolver.matchesExpectedAck(command, context(0xC5, 0x01, "F00403EE13BCE1772701")));
        assertFalse(resolver.matchesExpectedAck(command, context(0xC3, 0x02, "F0040704FFFFFFFFFFFF")));
    }

    private SelfIotCommandDO command(int type, int subType, String contentHex) {
        byte[] frame = LklGatewayMqttFrameCodec.buildDownlink(GATEWAY, ID, type, subType, LklHexUtils.fromHex(contentHex));
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("frameHex", LklHexUtils.toHex(frame));
        SelfIotCommandDO command = new SelfIotCommandDO();
        command.setGatewayMac(GATEWAY);
        command.setDeviceMac(GATEWAY);
        command.setProtocolCommandId(ID);
        command.setPayloadJson(JsonUtils.toJsonString(payload));
        command.setAction("mqtt_dynamic");
        return command;
    }

    private UplinkEventContext context(int type, int subType, String contentHex) {
        LklGatewayUplinkContentParser.DecodedContent decoded =
                LklGatewayUplinkContentParser.parse(type, subType, LklHexUtils.fromHex(contentHex));
        UplinkEventContext context = new UplinkEventContext();
        context.setGatewayMac(GATEWAY);
        context.setLogId(ID);
        context.setLogType(type);
        context.setLogTypeHex(String.format("%02X", type));
        context.setLogSubType(subType);
        context.setLogSubTypeHex(String.format("%02X", subType));
        context.setEventName(decoded.getEventName());
        context.setPayload(decoded.getFields());
        return context;
    }
}
