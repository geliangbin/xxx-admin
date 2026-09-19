package com.nexloko.lkl.module.hotel.service.iot.command;

import com.nexloko.lkl.framework.common.util.json.JsonUtils;
import com.nexloko.lkl.framework.iot.core.protocol.LklGatewayMqttFrameCodec;
import com.nexloko.lkl.framework.iot.core.util.LklHexUtils;
import com.nexloko.lkl.module.hotel.dal.dataobject.selfiot.SelfIotCommandDO;
import com.nexloko.lkl.module.hotel.dal.mysql.selfiot.SelfIotCommandMapper;
import com.nexloko.lkl.module.hotel.service.iot.debug.MqttDebugF004RelationService;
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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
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
    @Mock
    private MqttDebugF004RelationService mqttDebugF004RelationService;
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
        // 模拟另一个 MQTT business 线程刚刚把命令推进到成功终态：当前线程 CAS UPDATE 返回0。
        when(mapper.markAckResult(eq(command.getId()), eq(true), any(), eq("C3/02"),
                eq("上传指定F0配置"), any())).thenReturn(0);
        // confirmSameTerminalAck 使用条件 UPDATE 做 current read；只在数据库已经是同一终态时返回1。
        when(mapper.confirmSameTerminalAck(eq(command.getId()), eq(true), eq("C3/02"), any()))
                .thenReturn(1);

        String matchedCommandNo = matcher.match(context, "{}");

        assertEquals(command.getCommandNo(), matchedCommandNo);
        verify(mapper).confirmSameTerminalAck(eq(command.getId()), eq(true), eq("C3/02"), any());
    }

    @Test
    void f004BindMustRejectC502AsTerminalButAcceptC501() {
        SelfIotCommandDO bind = f004BindCommand();
        UplinkEventContext disconnected = f004ConnectedContext(COMMAND_ID);
        disconnected.setLogSubType(0x02);
        disconnected.setLogSubTypeHex("02");
        disconnected.setEventName("BLE直连门锁断开连接");
        disconnected.getPayload().put("connected", false);
        disconnected.getPayload().put("state", 0);
        disconnected.setContentHex("F00403F4F3628D4BF700");

        assertFalse(policyResolver.matchesExpectedAck(bind, disconnected),
                "BIND 过程中的 C5/02 只能表示断开/重连，不能结束绑定命令");
        assertTrue(policyResolver.matchesExpectedAck(bind, f004ConnectedContext(COMMAND_ID)),
                "BIND 只有 C5/01 才是连接成功终态");
    }

    @Test
    void concurrentDuplicateF004C501MustReplayDebugRelationProjection() {
        SelfIotCommandDO command = f004BindCommand();
        UplinkEventContext context = f004ConnectedContext(44L);

        // C5 eventLogId(44) 与下行 commandId 不同，先走 F004 语义匹配。
        when(mapper.selectPendingByGatewayMacAndProtocolCommandId(GATEWAY, 44L)).thenReturn(List.of());
        when(mapper.selectLatestByGatewayMacAndProtocolCommandId(GATEWAY, 44L)).thenReturn(null);
        when(mapper.selectPendingByGatewayMacAndAction(eq(GATEWAY), eq("bind_child"), any(), eq(50)))
                .thenReturn(List.of(command));
        when(mqttDebugF004RelationService.canAcceptTerminalAck(command, context)).thenReturn(true);
        // 模拟另一个 consumer 已经先提交 command.status=2/C5/01。
        when(mapper.markAckResult(eq(command.getId()), eq(true), any(), eq("C5/01"),
                eq("BLE直连门锁连接成功"), any())).thenReturn(0);
        when(mapper.confirmSameTerminalAck(eq(command.getId()), eq(true), eq("C5/01"), any()))
                .thenReturn(1);

        String matchedCommandNo = matcher.match(context, "{}");

        assertEquals(command.getCommandNo(), matchedCommandNo);
        verify(mqttDebugF004RelationService).applyAck(command, true, context);
    }

    @Test
    void sequentialDuplicateF004C501MustFindTerminalBySemanticSignatureAndReplayProjection() {
        SelfIotCommandDO completed = f004BindCommand();
        completed.setStatus(2);
        completed.setResultCode("C5/01");
        UplinkEventContext context = f004ConnectedContext(45L);

        // 前一个 consumer 已提交，pending 集合为空；C5 的 logId 又不是下行 commandId。
        when(mapper.selectPendingByGatewayMacAndProtocolCommandId(GATEWAY, 45L)).thenReturn(List.of());
        when(mapper.selectLatestByGatewayMacAndProtocolCommandId(GATEWAY, 45L)).thenReturn(null);
        when(mapper.selectPendingByGatewayMacAndAction(eq(GATEWAY), eq("bind_child"), any(), eq(50)))
                .thenReturn(List.of());
        when(mapper.selectRecentTerminalByGatewayMacAndAction(eq(GATEWAY), eq("bind_child"), any(), eq(50)))
                .thenReturn(List.of(completed));
        when(mqttDebugF004RelationService.canAcceptTerminalAck(completed, context)).thenReturn(true);
        when(mapper.markAckResult(eq(completed.getId()), eq(true), any(), eq("C5/01"),
                eq("BLE直连门锁连接成功"), any())).thenReturn(0);
        when(mapper.confirmSameTerminalAck(eq(completed.getId()), eq(true), eq("C5/01"), any()))
                .thenReturn(1);

        String matchedCommandNo = matcher.match(context, "{}");

        assertEquals(completed.getCommandNo(), matchedCommandNo);
        verify(mapper).selectRecentTerminalByGatewayMacAndAction(eq(GATEWAY), eq("bind_child"), any(), eq(50));
        verify(mqttDebugF004RelationService).applyAck(completed, true, context);
    }

    @Test
    void asynchronousF004C501WithoutCurrentRoundTripProofMustNotCloseCommandOrBindRelation() {
        SelfIotCommandDO command = f004BindCommand();
        UplinkEventContext context = f004ConnectedContext(99L);

        when(mapper.selectPendingByGatewayMacAndProtocolCommandId(GATEWAY, 99L)).thenReturn(List.of());
        when(mapper.selectLatestByGatewayMacAndProtocolCommandId(GATEWAY, 99L)).thenReturn(null);
        when(mapper.selectPendingByGatewayMacAndAction(eq(GATEWAY), eq("bind_child"), any(), eq(50)))
                .thenReturn(List.of(command));
        when(mqttDebugF004RelationService.canAcceptTerminalAck(command, context)).thenReturn(false);

        String matchedCommandNo = matcher.match(context, "{}");

        assertNull(matchedCommandNo);
        verify(mapper, never()).markAckResult(eq(command.getId()), eq(true), any(), eq("C5/01"), any(), any());
        verify(mqttDebugF004RelationService, never()).applyAck(command, true, context);
    }

    @Test
    void sequentialDuplicateF10aShouldRemainMatchedAfterCommandAlreadyCompleted() {
        SelfIotCommandDO completed = utcCommand();
        completed.setStatus(2);
        completed.setResultCode("C2/03");
        UplinkEventContext context = utcContext();

        // 前一个事务已经提交，因此本次 pending 查询为空；随后回看最新终态。
        when(mapper.selectPendingByGatewayMacAndProtocolCommandId(GATEWAY, COMMAND_ID))
                .thenReturn(List.of());
        when(mapper.selectLatestByGatewayMacAndProtocolCommandId(GATEWAY, COMMAND_ID))
                .thenReturn(completed);
        when(mapper.markAckResult(eq(completed.getId()), eq(true), any(), eq("C2/03"),
                eq("UTC对时成功"), any())).thenReturn(0);
        when(mapper.confirmSameTerminalAck(eq(completed.getId()), eq(true), eq("C2/03"), any()))
                .thenReturn(1);

        String matchedCommandNo = matcher.match(context, "{}");

        assertEquals(completed.getCommandNo(), matchedCommandNo);
        verify(mapper).selectLatestByGatewayMacAndProtocolCommandId(GATEWAY, COMMAND_ID);
        verify(mapper).confirmSameTerminalAck(eq(completed.getId()), eq(true), eq("C2/03"), any());
    }

    @Test
    void sequentialDuplicateF10aWithDifferentUtcMustNotBeMatched() {
        SelfIotCommandDO completed = utcCommand();
        completed.setStatus(2);
        completed.setResultCode("C2/03");
        UplinkEventContext wrongUtc = utcContext();
        wrongUtc.setContentHex("6AABAD78");
        wrongUtc.setUtcSeconds(0x6AABAD78L);
        wrongUtc.setPayload(LklGatewayUplinkContentParser.parse(
                0xC2, 0x03, LklHexUtils.fromHex("6AABAD78")).getFields());

        when(mapper.selectPendingByGatewayMacAndProtocolCommandId(GATEWAY, COMMAND_ID))
                .thenReturn(List.of());
        when(mapper.selectLatestByGatewayMacAndProtocolCommandId(GATEWAY, COMMAND_ID))
                .thenReturn(completed);

        String matchedCommandNo = matcher.match(wrongUtc, "{}");

        assertNull(matchedCommandNo);
        verify(mapper).selectLatestByGatewayMacAndProtocolCommandId(GATEWAY, COMMAND_ID);
    }

    private SelfIotCommandDO f004BindCommand() {
        String childMac = "F4F3628D4BF7";
        byte[] frame = LklGatewayMqttFrameCodec.buildDownlink(
                GATEWAY, COMMAND_ID, 0xF0, 0x04, LklHexUtils.fromHex("03" + childMac));
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("frameHex", LklHexUtils.toHex(frame));
        payload.put("contentHex", "03" + childMac);

        SelfIotCommandDO command = new SelfIotCommandDO();
        command.setId(996L);
        command.setCommandNo("CMD-F004-BIND-3");
        command.setGatewayMac(GATEWAY);
        command.setDeviceMac(childMac);
        command.setProtocolCommandId(COMMAND_ID);
        command.setPayloadJson(JsonUtils.toJsonString(payload));
        command.setAction("bind_child");
        command.setAckMode(CommandAckPolicyResolver.ACK_MODE_PROGRESS);
        command.setSourceType(CommandAckPolicyResolver.SOURCE_DEBUG);
        return command;
    }

    private UplinkEventContext f004ConnectedContext(long eventLogId) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("configMarker", "F00403");
        payload.put("slotIndex", 3);
        payload.put("childMac", "F4F3628D4BF7");
        payload.put("connected", true);
        payload.put("state", 1);

        UplinkEventContext context = new UplinkEventContext();
        context.setGatewayMac(GATEWAY);
        context.setLogId(eventLogId);
        context.setLogType(0xC5);
        context.setLogTypeHex("C5");
        context.setLogSubType(0x01);
        context.setLogSubTypeHex("01");
        context.setEventName("BLE直连门锁连接成功");
        context.setCategory("BLE_LOCK");
        context.setPayload(payload);
        context.setContentHex("F00403F4F3628D4BF701");
        return context;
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

    private SelfIotCommandDO utcCommand() {
        byte[] frame = LklGatewayMqttFrameCodec.buildDownlink(
                GATEWAY, COMMAND_ID, 0xF1, 0x0A, LklHexUtils.fromHex("6AABAD79"));
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("frameHex", LklHexUtils.toHex(frame));

        SelfIotCommandDO command = new SelfIotCommandDO();
        command.setId(483L);
        command.setCommandNo("CMD-UTC-F10A");
        command.setGatewayMac(GATEWAY);
        command.setDeviceMac(GATEWAY);
        command.setProtocolCommandId(COMMAND_ID);
        command.setPayloadJson(JsonUtils.toJsonString(payload));
        command.setAction("mqtt_dynamic");
        command.setAckMode(CommandAckPolicyResolver.ACK_MODE_STRICT);
        return command;
    }

    private UplinkEventContext utcContext() {
        LklGatewayUplinkContentParser.DecodedContent decoded = LklGatewayUplinkContentParser.parse(
                0xC2, 0x03, LklHexUtils.fromHex("6AABAD79"));
        UplinkEventContext context = new UplinkEventContext();
        context.setGatewayMac(GATEWAY);
        context.setLogId(COMMAND_ID);
        context.setLogType(0xC2);
        context.setLogTypeHex("C2");
        context.setLogSubType(0x03);
        context.setLogSubTypeHex("03");
        context.setEventName(decoded.getEventName());
        context.setPayload(decoded.getFields());
        context.setContentHex("6AABAD79");
        context.setUtcSeconds(0x6AABAD79L);
        return context;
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
