package com.nexloko.lkl.module.hotel.service.iot.debug;

import com.nexloko.lkl.framework.common.util.json.JsonUtils;
import com.nexloko.lkl.module.hotel.dal.dataobject.selfiot.SelfIotCommandDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.selfiot.SelfIotMqttDebugF004RelationDO;
import com.nexloko.lkl.module.hotel.dal.mysql.device.DeviceMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.roomdevicebind.RoomDeviceBindMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.selfiot.SelfIotCommandMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.selfiot.SelfIotDeviceEventMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.selfiot.SelfIotGatewayTopologyMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.selfiot.SelfIotMqttDebugF004RelationMapper;
import com.nexloko.lkl.module.hotel.service.iot.command.CommandAckPolicyResolver;
import com.nexloko.lkl.module.hotel.service.iot.mqtt.UplinkEventContext;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class MqttDebugF004RelationServiceTest {

    private static final String GATEWAY = "789F3800000C";
    private static final String CHILD = "CDC4D63D55E0";
    private static final long BIND_ID = 1789786789L;
    private static final long UNBIND_ID = 1789786154L;

    @Mock private SelfIotMqttDebugF004RelationMapper debugRelationMapper;
    @Mock private SelfIotCommandMapper commandMapper;
    @Mock private SelfIotDeviceEventMapper eventMapper;
    @Mock private SelfIotGatewayTopologyMapper topologyMapper;
    @Mock private DeviceMapper deviceMapper;
    @Mock private RoomDeviceBindMapper roomDeviceBindMapper;
    @InjectMocks private MqttDebugF004RelationService service;

    @Test
    void bindC501ShouldBeTheOnlySuccessThatChangesUnboundToBound() {
        SelfIotMqttDebugF004RelationDO unbound = relation(MqttDebugF004RelationService.STATUS_UNBOUND, BIND_ID);
        unbound.setSlotNo(null);
        SelfIotCommandDO command = command("bind_child", BIND_ID, "01" + CHILD);
        UplinkEventContext c501 = event(0xC5, 0x01, "BLE直连门锁连接成功");

        when(debugRelationMapper.selectByGatewayChild(GATEWAY, CHILD)).thenReturn(unbound);
        when(eventMapper.existsMatchedCommandEvent(command.getCommandNo(), "C3", "02")).thenReturn(true);
        when(debugRelationMapper.applyConfirmedState(
                eq(GATEWAY), eq(CHILD), eq(MqttDebugF004RelationService.STATUS_UNBOUND),
                eq(MqttDebugF004RelationService.STATUS_BOUND), eq(1), eq(false),
                eq(command.getCommandNo()), eq(BIND_ID), eq("C5/01"),
                eq("BLE直连门锁连接成功"), eq("BLE_LOCK"), eq("BLE直连门锁连接成功"),
                any(LocalDateTime.class)))
                .thenReturn(1);

        service.applyAck(command, true, c501);

        verify(debugRelationMapper).applyConfirmedState(
                eq(GATEWAY), eq(CHILD), eq(MqttDebugF004RelationService.STATUS_UNBOUND),
                eq(MqttDebugF004RelationService.STATUS_BOUND), eq(1), eq(false),
                eq(command.getCommandNo()), eq(BIND_ID), eq("C5/01"),
                eq("BLE直连门锁连接成功"), eq("BLE_LOCK"), eq("BLE直连门锁连接成功"),
                any(LocalDateTime.class));
    }

    @Test
    void bindC502MustStayProgressAndNeverCreateBindingEvenIfCallerPassesSuccessTrue() {
        SelfIotCommandDO command = command("bind_child", BIND_ID, "01" + CHILD);
        UplinkEventContext c502 = event(0xC5, 0x02, "BLE直连门锁断开连接");

        service.applyAck(command, true, c502);

        verify(debugRelationMapper).recordAttemptResultIfCurrent(
                eq(GATEWAY), eq(CHILD), eq(BIND_ID), eq(command.getCommandNo()),
                eq("C5/02"), eq("BLE直连门锁断开连接"), eq("BLE_LOCK"),
                eq("BLE直连门锁断开连接"), any(LocalDateTime.class));
        verify(debugRelationMapper, never()).applyConfirmedState(
                any(), any(), anyInt(), anyInt(), any(), anyBoolean(),
                any(), any(), any(), any(), any(), any(), any());
    }

    @Test
    void unbindC502ShouldBeTheOnlySuccessThatChangesBoundToUnbound() {
        SelfIotMqttDebugF004RelationDO bound = relation(MqttDebugF004RelationService.STATUS_BOUND, UNBIND_ID);
        bound.setSlotNo(1);
        SelfIotCommandDO command = command("unbind_child", UNBIND_ID, "00" + CHILD);
        UplinkEventContext c502 = event(0xC5, 0x02, "BLE直连门锁断开连接");
        c502.setLogId(UNBIND_ID);

        when(debugRelationMapper.selectByGatewayChild(GATEWAY, CHILD)).thenReturn(bound);
        when(debugRelationMapper.applyConfirmedState(
                eq(GATEWAY), eq(CHILD), eq(MqttDebugF004RelationService.STATUS_BOUND),
                eq(MqttDebugF004RelationService.STATUS_UNBOUND), isNull(), eq(true),
                eq(command.getCommandNo()), eq(UNBIND_ID), eq("C5/02"),
                eq("BLE直连门锁断开连接"), eq("BLE_LOCK"), eq("BLE直连门锁断开连接"),
                any(LocalDateTime.class)))
                .thenReturn(1);

        service.applyAck(command, true, c502);

        verify(debugRelationMapper).applyConfirmedState(
                eq(GATEWAY), eq(CHILD), eq(MqttDebugF004RelationService.STATUS_BOUND),
                eq(MqttDebugF004RelationService.STATUS_UNBOUND), isNull(), eq(true),
                eq(command.getCommandNo()), eq(UNBIND_ID), eq("C5/02"),
                eq("BLE直连门锁断开连接"), eq("BLE_LOCK"), eq("BLE直连门锁断开连接"),
                any(LocalDateTime.class));
    }

    @Test
    void staleSuccessAckFromSupersededAttemptMustNotChangeConfirmedState() {
        SelfIotMqttDebugF004RelationDO current = relation(MqttDebugF004RelationService.STATUS_UNBOUND, BIND_ID + 100);
        current.setSlotNo(null);
        SelfIotCommandDO stale = command("bind_child", BIND_ID, "01" + CHILD);

        when(debugRelationMapper.selectByGatewayChild(GATEWAY, CHILD)).thenReturn(current);

        service.applyAck(stale, true, event(0xC5, 0x01, "BLE直连门锁连接成功"));

        verify(debugRelationMapper, never()).applyConfirmedState(
                any(), any(), anyInt(), anyInt(), any(), anyBoolean(),
                any(), any(), any(), any(), any(), any(), any());
    }

    @Test
    void currentBindingsShouldExposeOnlyC501ConfirmedBoundRows() {
        SelfIotMqttDebugF004RelationDO bound = relation(MqttDebugF004RelationService.STATUS_BOUND, BIND_ID);
        SelfIotMqttDebugF004RelationDO unbound = relation(MqttDebugF004RelationService.STATUS_UNBOUND, UNBIND_ID);
        unbound.setId(101L);
        unbound.setChildMac("112233445566");
        unbound.setSlotNo(null);
        when(debugRelationMapper.selectByGateway(GATEWAY)).thenReturn(List.of(bound, unbound));
        SelfIotCommandDO confirmed = confirmedBindCommand(BIND_ID);
        when(commandMapper.selectByCommandNo(bound.getLastCommandNo())).thenReturn(confirmed);
        when(eventMapper.existsMatchedCommandEvent(confirmed.getCommandNo(), "C5", "01")).thenReturn(true);
        when(eventMapper.existsMatchedCommandEvent(confirmed.getCommandNo(), "C5", "01", BIND_ID)).thenReturn(false);
        when(eventMapper.existsMatchedCommandEvent(confirmed.getCommandNo(), "C3", "02")).thenReturn(true);

        List<MqttDebugF004RelationService.BindingView> rows = service.listCurrentBindings(GATEWAY);

        assertEquals(1, rows.size());
        assertEquals(CHILD, rows.get(0).getChildMac());
        assertEquals(MqttDebugF004RelationService.STATUS_BOUND, rows.get(0).getStatus());
        assertEquals("已绑定", rows.get(0).getStatusName());
        verifyNoInteractions(topologyMapper);
    }

    @Test
    void currentBindingsMustHideBoundRowWhenC501HasNoCurrentDownlinkRoundTripProof() {
        SelfIotMqttDebugF004RelationDO bound = relation(MqttDebugF004RelationService.STATUS_BOUND, BIND_ID);
        SelfIotCommandDO completed = confirmedBindCommand(BIND_ID);

        when(debugRelationMapper.selectByGateway(GATEWAY)).thenReturn(List.of(bound));
        when(commandMapper.selectByCommandNo(bound.getLastCommandNo())).thenReturn(completed);
        when(eventMapper.existsMatchedCommandEvent(completed.getCommandNo(), "C5", "01")).thenReturn(true);
        when(eventMapper.existsMatchedCommandEvent(completed.getCommandNo(), "C5", "01", BIND_ID)).thenReturn(false);
        when(eventMapper.existsMatchedCommandEvent(completed.getCommandNo(), "C3", "02")).thenReturn(false);

        List<MqttDebugF004RelationService.BindingView> rows = service.listCurrentBindings(GATEWAY);

        assertTrue(rows.isEmpty(), "没有本轮下行回显闭环证据时，即使旧数据 status=BOUND 也不能展示已绑定");
    }

    @Test
    void precheckShouldAllowBindRetryWhileStillUnbound() {
        SelfIotMqttDebugF004RelationDO unbound = relation(MqttDebugF004RelationService.STATUS_UNBOUND, BIND_ID);
        unbound.setSlotNo(null);
        when(debugRelationMapper.selectByGatewayChild(GATEWAY, CHILD)).thenReturn(unbound);
        when(debugRelationMapper.selectByGateway(GATEWAY)).thenReturn(List.of(unbound));

        MqttDebugF004RelationService.PrecheckResult result = service.precheck(GATEWAY, CHILD, 1, false);

        assertTrue(result.isAvailable());
        assertFalse(result.isAlreadyBoundToCurrentGateway());
    }

    @Test
    void precheckShouldAllowUnbindRetryUntilC502ActuallyRemovesConfirmedBinding() {
        SelfIotMqttDebugF004RelationDO bound = relation(MqttDebugF004RelationService.STATUS_BOUND, UNBIND_ID);
        bound.setSlotNo(1);
        when(debugRelationMapper.selectByGatewayChild(GATEWAY, CHILD)).thenReturn(bound);
        SelfIotCommandDO confirmed = confirmedBindCommand(UNBIND_ID);
        // relation 的 lastCommandNo 是 CMD-UNBIND_ID；这里构造一条已确认 bind 命令作为当前 BOUND 来源。
        confirmed.setCommandNo(bound.getLastCommandNo());
        confirmed.setProtocolCommandId(UNBIND_ID);
        when(commandMapper.selectByCommandNo(bound.getLastCommandNo())).thenReturn(confirmed);
        when(eventMapper.existsMatchedCommandEvent(confirmed.getCommandNo(), "C5", "01")).thenReturn(true);
        when(eventMapper.existsMatchedCommandEvent(confirmed.getCommandNo(), "C5", "01", UNBIND_ID)).thenReturn(false);
        when(eventMapper.existsMatchedCommandEvent(confirmed.getCommandNo(), "C3", "02")).thenReturn(true);

        MqttDebugF004RelationService.PrecheckResult result = service.precheck(GATEWAY, CHILD, null, true);

        assertTrue(result.isAvailable());
        assertTrue(result.isAlreadyBoundToCurrentGateway());
        assertEquals(1, result.getSlotNo());
    }

    @Test
    void precheckShouldAllowForceUnbindWhenNoConfirmedRelationExists() {
        when(debugRelationMapper.selectByGatewayChild(GATEWAY, CHILD)).thenReturn(null);

        MqttDebugF004RelationService.PrecheckResult result = service.precheck(GATEWAY, CHILD, null, true);

        assertTrue(result.isAvailable());
        assertFalse(result.isAlreadyBoundToCurrentGateway());
        assertEquals(null, result.getSlotNo());
    }

    @Test
    void forceUnbindC502ShouldCompleteRoundTripButRemainUnbound() {
        SelfIotMqttDebugF004RelationDO unbound = relation(MqttDebugF004RelationService.STATUS_UNBOUND, UNBIND_ID);
        unbound.setSlotNo(null);
        SelfIotCommandDO command = command("unbind_child", UNBIND_ID, "00" + CHILD);
        UplinkEventContext c502 = event(0xC5, 0x02, "BLE直连门锁断开连接");
        c502.setLogId(UNBIND_ID);

        when(debugRelationMapper.selectByGatewayChild(GATEWAY, CHILD)).thenReturn(unbound);
        when(debugRelationMapper.applyConfirmedState(
                eq(GATEWAY), eq(CHILD), eq(MqttDebugF004RelationService.STATUS_UNBOUND),
                eq(MqttDebugF004RelationService.STATUS_UNBOUND), isNull(), eq(true),
                eq(command.getCommandNo()), eq(UNBIND_ID), eq("C5/02"),
                eq("BLE直连门锁断开连接"), eq("BLE_LOCK"), eq("BLE直连门锁断开连接"),
                any(LocalDateTime.class)))
                .thenReturn(1);

        service.applyAck(command, true, c502);

        verify(debugRelationMapper).applyConfirmedState(
                eq(GATEWAY), eq(CHILD), eq(MqttDebugF004RelationService.STATUS_UNBOUND),
                eq(MqttDebugF004RelationService.STATUS_UNBOUND), isNull(), eq(true),
                eq(command.getCommandNo()), eq(UNBIND_ID), eq("C5/02"),
                eq("BLE直连门锁断开连接"), eq("BLE_LOCK"), eq("BLE直连门锁断开连接"),
                any(LocalDateTime.class));
    }

    @Test
    void listBindingsShouldNotMergeFormalTopologyByDefault() {
        when(debugRelationMapper.selectByGateway(GATEWAY)).thenReturn(Collections.emptyList());

        List<MqttDebugF004RelationService.BindingView> rows = service.listCurrentBindings(GATEWAY);

        assertEquals(0, rows.size());
        verifyNoInteractions(topologyMapper);
    }

    @Test
    void resetHistoryShouldCancelPendingCommandsThenHardDeleteDebugRelations() {
        when(commandMapper.cancelPendingDebugF004ByGateway(eq(GATEWAY), any())).thenReturn(2);
        when(debugRelationMapper.hardDeleteByGateway(GATEWAY)).thenReturn(3);

        MqttDebugF004RelationService.ResetResult result = service.resetGatewayHistory(GATEWAY);

        assertEquals(2, result.getPendingCommandsCancelled());
        assertEquals(3, result.getRelationRowsDeleted());
        assertTrue(result.isCommandEventHistoryPreserved());
        assertFalse(result.isFormalBusinessDataTouched());
        verify(commandMapper).cancelPendingDebugF004ByGateway(eq(GATEWAY), any());
        verify(debugRelationMapper).hardDeleteByGateway(GATEWAY);
        verifyNoInteractions(topologyMapper, deviceMapper, roomDeviceBindMapper);
    }

    private SelfIotMqttDebugF004RelationDO relation(int status, long protocolCommandId) {
        SelfIotMqttDebugF004RelationDO row = new SelfIotMqttDebugF004RelationDO();
        row.setId(100L);
        row.setGatewayMac(GATEWAY);
        row.setChildMac(CHILD);
        row.setSlotNo(status == MqttDebugF004RelationService.STATUS_BOUND ? 1 : null);
        row.setStatus(status);
        row.setRelationSource("MQTT_DEBUG");
        row.setLastCommandNo("CMD-" + protocolCommandId);
        row.setLastProtocolCommandId(protocolCommandId);
        row.setLastResultCode("PENDING");
        row.setLastResultMsg("test");
        row.setUpdateTime(LocalDateTime.now());
        row.setDeleted(false);
        return row;
    }

    private SelfIotCommandDO confirmedBindCommand(long protocolCommandId) {
        SelfIotCommandDO command = command("bind_child", protocolCommandId, "01" + CHILD);
        command.setStatus(2);
        command.setResultCode("C5/01");
        return command;
    }

    private SelfIotCommandDO command(String action, long protocolCommandId, String contentHex) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("cmdType", "F0");
        payload.put("cmdSubType", "04");
        payload.put("contentHex", contentHex);

        SelfIotCommandDO command = new SelfIotCommandDO();
        command.setId(996L);
        command.setCommandNo("CMD-" + protocolCommandId);
        command.setGatewayMac(GATEWAY);
        command.setDeviceMac(CHILD);
        command.setProtocolCommandId(protocolCommandId);
        command.setAction(action);
        command.setAckMode(CommandAckPolicyResolver.ACK_MODE_PROGRESS);
        command.setSourceType(CommandAckPolicyResolver.SOURCE_DEBUG);
        command.setPayloadJson(JsonUtils.toJsonString(payload));
        return command;
    }

    private UplinkEventContext event(int type, int subType, String eventName) {
        UplinkEventContext context = new UplinkEventContext();
        context.setLogType(type);
        context.setLogSubType(subType);
        context.setLogTypeHex(String.format("%02X", type));
        context.setLogSubTypeHex(String.format("%02X", subType));
        context.setEventName(eventName);
        context.setCategory("BLE_LOCK");
        return context;
    }
}
