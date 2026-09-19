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
    void f001ShouldCorrelateMatchingC302ReadbackWithoutBecomingTimeoutRequired() {
        SelfIotCommandDO command = command(0xF0, 0x01, "6E65786C6F6B6F");
        UplinkEventContext context = context(0xC3, 0x02, "F001076E65786C6F6B6F");
        String ackMode = resolver.resolveAckMode(command);

        assertEquals(CommandAckPolicyResolver.ACK_MODE_READBACK, ackMode);
        assertFalse(resolver.waitsForTerminalAck(ackMode));
        assertTrue(resolver.acceptsCorrelatedResponse(ackMode));
        assertTrue(resolver.matchesExpectedAck(command, context));
    }

    @Test
    void f001ShouldRejectC302ReadbackWhenWifiValueDiffers() {
        SelfIotCommandDO command = command(0xF0, 0x01, "6E65786C6F6B6F");
        UplinkEventContext context = context(0xC3, 0x02, "F001086E65786C6F6B6F31");

        assertFalse(resolver.matchesExpectedAck(command, context));
    }



    @Test
    void f001ShouldNotTreatRedactedLiteralAsWildcard() {
        SelfIotCommandDO command = command(0xF0, 0x01, "6E65786C6F6B6F");
        UplinkEventContext context = context(0xC3, 0x02, "F001076E65786C6F6B6F");
        Map<String, Object> payload = new LinkedHashMap<>(context.getPayload());
        Map<String, Object> configuration = new LinkedHashMap<>((Map<String, Object>) payload.get("configuration"));
        configuration.put("valueHex", "<REDACTED>");
        payload.put("configuration", configuration);
        context.setPayload(payload);

        assertFalse(resolver.matchesExpectedAck(command, context));
    }


    @Test
    void f10aShouldMatchOnlyC203EchoingTheSameUtcValue() {
        SelfIotCommandDO command = command(0xF1, 0x0A, "6AABA0B2");

        assertEquals(CommandAckPolicyResolver.ACK_MODE_STRICT, resolver.resolveAckMode(command));

        UplinkEventContext ok = context(0xC2, 0x03, "6AABA0B2");
        ok.setUtcSeconds(0x6AABA0B2L);
        assertTrue(resolver.matchesExpectedAck(command, ok));

        UplinkEventContext wrongEcho = context(0xC2, 0x03, "6AAB9E7B");
        wrongEcho.setUtcSeconds(0x6AABA0B2L);
        assertFalse(resolver.matchesExpectedAck(command, wrongEcho));

        UplinkEventContext staleFrameUtc = context(0xC2, 0x03, "6AABA0B2");
        staleFrameUtc.setUtcSeconds(0x6AABA0B2L - 10L);
        assertFalse(resolver.matchesExpectedAck(command, staleFrameUtc));

        UplinkEventContext wrongType = context(0xC2, 0x02, "6AABA0B2");
        wrongType.setUtcSeconds(0x6AABA0B2L);
        assertFalse(resolver.matchesExpectedAck(command, wrongType));
    }

    @Test
    void f109OtaShouldUseProgressAndMatchC204ToC207Echo() {
        SelfIotCommandDO command = command(0xF1, 0x09, "25");
        command.setAction("upgrade");

        assertEquals(CommandAckPolicyResolver.ACK_MODE_PROGRESS, resolver.resolveAckMode(command));
        assertTrue(resolver.matchesExpectedAck(command, context(0xC2, 0x04, "F1090125")));
        assertTrue(resolver.matchesExpectedAck(command, context(0xC2, 0x07, "F1090125")));
        assertFalse(resolver.matchesExpectedAck(command, context(0xC2, 0x04, "F1080105")));
    }

    @Test
    void f301ShouldAlsoValidateLockMacForC401() {
        SelfIotCommandDO command = command(0xF3, 0x01, "DB74B85F30D6A001");
        assertTrue(resolver.matchesExpectedAck(command, context(0xC4, 0x01, "DB74B85F30D6B001")));
        assertFalse(resolver.matchesExpectedAck(command, context(0xC4, 0x01, "EE13BCE17727B001")));
    }

    @Test
    void f004C302ShouldMatchExactConfigAndRemainProgressForBindAndUnbind() {
        SelfIotCommandDO bind = command(0xF0, 0x04, "03EE13BCE17727");
        bind.setAction("bind_child");
        bind.setDeviceMac("EE13BCE17727");
        UplinkEventContext bindAccepted = context(0xC3, 0x02, "F0040703EE13BCE17727");
        assertTrue(resolver.matchesExpectedAck(bind, bindAccepted));
        assertTrue(resolver.isProgressEvent(bind, bindAccepted));
        assertFalse(resolver.matchesExpectedAck(bind, context(0xC3, 0x02, "F0040704EE13BCE17727")));

        SelfIotCommandDO unbind = command(0xF0, 0x04, "00EE13BCE17727");
        unbind.setAction("unbind_child");
        unbind.setDeviceMac("EE13BCE17727");
        UplinkEventContext unbindAccepted = context(0xC3, 0x02, "F0040700EE13BCE17727");
        assertTrue(resolver.matchesExpectedAck(unbind, unbindAccepted));
        assertTrue(resolver.isProgressEvent(unbind, unbindAccepted));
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
    void unbindF004ShouldOnlyAcceptC502WithSameRealChildMac() {
        SelfIotCommandDO command = command(0xF0, 0x04, "00EE13BCE17727");
        command.setAction("unbind_child");
        command.setDeviceMac("EE13BCE17727");

        UplinkEventContext c502SameMac = context(0xC5, 0x02, "F00403EE13BCE1772700");
        assertTrue(resolver.matchesExpectedAck(command, c502SameMac));
        assertFalse(resolver.isProgressEvent(command, c502SameMac));

        // 解绑下行不再依赖 slot；设备回执仍可携带原槽位，因此不同 slot 也按真实 MAC 关联。
        assertTrue(resolver.matchesExpectedAck(command, context(0xC5, 0x02, "F00404EE13BCE1772700")));
        assertFalse(resolver.matchesExpectedAck(command, context(0xC5, 0x02, "F00403FFFFFFFFFFFF00")));
        assertFalse(resolver.matchesExpectedAck(command, context(0xC5, 0x02, "F00403AA13BCE1772700")));
        assertFalse(resolver.matchesExpectedAck(command, context(0xC5, 0x01, "F00403EE13BCE1772701")));

        // C3/02 允许作为“配置已接受”的过程ACK，但必须与本次 00+真实MAC 完整一致；
        // 历史 slot + FF6 清槽回读不能误关联到新解绑命令。
        UplinkEventContext accepted = context(0xC3, 0x02, "F0040700EE13BCE17727");
        assertTrue(resolver.matchesExpectedAck(command, accepted));
        assertTrue(resolver.isProgressEvent(command, accepted));
        assertFalse(resolver.matchesExpectedAck(command, context(0xC3, 0x02, "F0040703FFFFFFFFFFFF")));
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
