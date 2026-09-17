package com.nexloko.lkl.module.hotel.service.iot.command;

import com.nexloko.lkl.framework.common.util.json.JsonUtils;
import com.nexloko.lkl.framework.iot.core.protocol.LklGatewayMqttFrameCodec;
import com.nexloko.lkl.framework.iot.core.util.LklHexUtils;
import com.nexloko.lkl.module.hotel.dal.dataobject.selfiot.SelfIotCommandDO;
import com.nexloko.lkl.module.hotel.dal.mysql.selfiot.SelfIotCommandMapper;
import com.nexloko.lkl.module.hotel.service.iot.mqtt.LklGatewayUplinkContentParser;
import com.nexloko.lkl.module.hotel.service.iot.mqtt.UplinkEventContext;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CommandAckMatcherReadbackTest {

    private static final String GATEWAY = "789F3800000C";
    private static final long COMMAND_ID = 0x6AAA4C32L;

    @Mock
    private SelfIotCommandMapper mapper;
    @Spy
    private CommandAckPolicyResolver policyResolver = new CommandAckPolicyResolver();
    @InjectMocks
    private CommandAckMatcher matcher;

    @Test
    void f001C302ReadbackShouldCloseTheMatchingCommand() {
        SelfIotCommandDO command = command();
        UplinkEventContext context = context();
        when(mapper.selectPendingByGatewayMacAndProtocolCommandId(GATEWAY, COMMAND_ID))
                .thenReturn(List.of(command));
        when(mapper.markAckResult(eq(command.getId()), eq(true), any(), eq("C3/02"),
                eq("上传指定F0配置"), any())).thenReturn(1);

        String matchedCommandNo = matcher.match(context, "{}");

        assertEquals(command.getCommandNo(), matchedCommandNo);
        verify(mapper).markAckResult(eq(command.getId()), eq(true), any(), eq("C3/02"),
                eq("上传指定F0配置"), any());
    }


    @Test
    void duplicatedF002C302ReadbackShouldRemainMatchedAfterAnotherThreadAlreadyClosedCommand() {
        SelfIotCommandDO command = wifiPasswordCommand();
        UplinkEventContext context = wifiPasswordContext();
        when(mapper.selectPendingByGatewayMacAndProtocolCommandId(GATEWAY, COMMAND_ID))
                .thenReturn(List.of(command));
        // 模拟另一个 MQTT business 线程刚刚把命令推进到成功终态。
        when(mapper.markAckResult(eq(command.getId()), eq(true), any(), eq("C3/02"),
                eq("上传指定F0配置"), any())).thenReturn(0);
        SelfIotCommandDO completed = wifiPasswordCommand();
        completed.setStatus(2);
        completed.setResultCode("C3/02");
        when(mapper.selectLatestForUpdateByGatewayMacAndProtocolCommandId(GATEWAY, COMMAND_ID))
                .thenReturn(completed);

        String matchedCommandNo = matcher.match(context, "{}");

        assertEquals(command.getCommandNo(), matchedCommandNo);
        verify(mapper).selectLatestForUpdateByGatewayMacAndProtocolCommandId(GATEWAY, COMMAND_ID);
    }

    private SelfIotCommandDO command() {
        byte[] frame = LklGatewayMqttFrameCodec.buildDownlink(
                GATEWAY, COMMAND_ID, 0xF0, 0x01, LklHexUtils.fromHex("6E65786C6F6B6F"));
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("frameHex", LklHexUtils.toHex(frame));

        SelfIotCommandDO command = new SelfIotCommandDO();
        command.setId(481L);
        command.setCommandNo("CMD2100132255717801984");
        command.setGatewayMac(GATEWAY);
        command.setDeviceMac(GATEWAY);
        command.setProtocolCommandId(COMMAND_ID);
        command.setPayloadJson(JsonUtils.toJsonString(payload));
        command.setAction("mqtt_dynamic");
        command.setAckMode(CommandAckPolicyResolver.ACK_MODE_READBACK);
        return command;
    }

    private SelfIotCommandDO wifiPasswordCommand() {
        byte[] frame = LklGatewayMqttFrameCodec.buildDownlink(
                GATEWAY, COMMAND_ID, 0xF0, 0x02, LklHexUtils.fromHex("3132333435363738"));
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("frameHex", LklHexUtils.toHex(frame));

        SelfIotCommandDO command = new SelfIotCommandDO();
        command.setId(482L);
        command.setCommandNo("CMD-WIFI-F002");
        command.setGatewayMac(GATEWAY);
        command.setDeviceMac(GATEWAY);
        command.setProtocolCommandId(COMMAND_ID);
        command.setPayloadJson(JsonUtils.toJsonString(payload));
        command.setAction("mqtt_dynamic");
        command.setAckMode(CommandAckPolicyResolver.ACK_MODE_READBACK);
        return command;
    }

    private UplinkEventContext wifiPasswordContext() {
        LklGatewayUplinkContentParser.DecodedContent decoded = LklGatewayUplinkContentParser.parse(
                0xC3, 0x02, LklHexUtils.fromHex("F002083132333435363738"));
        UplinkEventContext context = new UplinkEventContext();
        context.setGatewayMac(GATEWAY);
        context.setLogId(COMMAND_ID);
        context.setLogType(0xC3);
        context.setLogTypeHex("C3");
        context.setLogSubType(0x02);
        context.setLogSubTypeHex("02");
        context.setEventName(decoded.getEventName());
        context.setPayload(decoded.getFields());
        return context;
    }

    private UplinkEventContext context() {
        LklGatewayUplinkContentParser.DecodedContent decoded = LklGatewayUplinkContentParser.parse(
                0xC3, 0x02, LklHexUtils.fromHex("F001076E65786C6F6B6F"));
        UplinkEventContext context = new UplinkEventContext();
        context.setGatewayMac(GATEWAY);
        context.setLogId(COMMAND_ID);
        context.setLogType(0xC3);
        context.setLogTypeHex("C3");
        context.setLogSubType(0x02);
        context.setLogSubTypeHex("02");
        context.setEventName(decoded.getEventName());
        context.setPayload(decoded.getFields());
        return context;
    }
}
