package com.nexloko.lkl.module.hotel.service.iot.debug;

import com.nexloko.lkl.framework.common.util.json.JsonUtils;
import com.nexloko.lkl.module.hotel.dal.dataobject.selfiot.SelfIotCommandDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.selfiot.SelfIotMqttDebugF004RelationDO;
import com.nexloko.lkl.module.hotel.dal.mysql.device.DeviceMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.roomdevicebind.RoomDeviceBindMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.selfiot.SelfIotCommandMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.selfiot.SelfIotGatewayTopologyMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.selfiot.SelfIotMqttDebugF004RelationMapper;
import com.nexloko.lkl.module.hotel.service.iot.command.CommandAckPolicyResolver;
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
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class MqttDebugF004RelationServiceTest {

    private static final String GATEWAY = "789F3800000C";
    private static final String CHILD = "F4F3628D4BF7";

    @Mock private SelfIotMqttDebugF004RelationMapper debugRelationMapper;
    @Mock private SelfIotCommandMapper commandMapper;
    @Mock private SelfIotGatewayTopologyMapper topologyMapper;
    @Mock private DeviceMapper deviceMapper;
    @Mock private RoomDeviceBindMapper roomDeviceBindMapper;
    @InjectMocks private MqttDebugF004RelationService service;

    @Test
    void listBindingsShouldReadRepairPendingBindWhenCommandAlreadyC501Success() {
        SelfIotMqttDebugF004RelationDO pending = relation(0);
        SelfIotMqttDebugF004RelationDO bound = relation(1);
        bound.setLastResultCode("C5/01");
        bound.setLastResultMsg("BLE直连门锁连接成功");
        bound.setLastAckTime(LocalDateTime.now());

        SelfIotCommandDO command = bindCommand();
        command.setStatus(2);
        command.setResultCode("C5/01");
        command.setResultMsg("BLE直连门锁连接成功");

        when(debugRelationMapper.selectByGateway(GATEWAY))
                .thenReturn(List.of(pending), List.of(bound));
        when(commandMapper.selectByCommandNo(command.getCommandNo())).thenReturn(command);
        // applyAck 内先读取 pending，read-repair 再回读 bound 验证修复结果。
        when(debugRelationMapper.selectByGatewayChild(GATEWAY, CHILD))
                .thenReturn(pending, bound);
        when(debugRelationMapper.applyTerminalResult(
                eq(GATEWAY), eq(CHILD), eq(0), eq(1), eq(3), eq(false),
                eq(command.getCommandNo()), eq(command.getProtocolCommandId()), eq("C5/01"),
                eq("BLE直连门锁连接成功"), any(), any(), any(LocalDateTime.class)))
                .thenReturn(1);
        when(topologyMapper.selectActiveChildrenByGatewayMac(GATEWAY)).thenReturn(Collections.emptyList());

        List<MqttDebugF004RelationService.BindingView> rows = service.listCurrentBindings(GATEWAY);

        assertEquals(1, rows.size());
        assertEquals(1, rows.get(0).getStatus());
        assertEquals("已绑定", rows.get(0).getStatusName());
        verify(commandMapper).selectByCommandNo(command.getCommandNo());
        verify(debugRelationMapper).applyTerminalResult(
                eq(GATEWAY), eq(CHILD), eq(0), eq(1), eq(3), eq(false),
                eq(command.getCommandNo()), eq(command.getProtocolCommandId()), eq("C5/01"),
                eq("BLE直连门锁连接成功"), any(), any(), any(LocalDateTime.class));
    }

    private SelfIotMqttDebugF004RelationDO relation(int status) {
        SelfIotMqttDebugF004RelationDO row = new SelfIotMqttDebugF004RelationDO();
        row.setId(100L);
        row.setGatewayMac(GATEWAY);
        row.setChildMac(CHILD);
        row.setSlotNo(3);
        row.setStatus(status);
        row.setRelationSource("MQTT_DEBUG");
        row.setLastCommandNo("CMD-F004-BIND-3");
        row.setLastProtocolCommandId(1789718685L);
        row.setLastResultCode(status == 0 ? "PENDING" : "C5/01");
        row.setLastResultMsg(status == 0 ? "等待F0/04绑定真实回执" : "BLE直连门锁连接成功");
        row.setUpdateTime(LocalDateTime.now());
        row.setDeleted(false);
        return row;
    }

    private SelfIotCommandDO bindCommand() {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("cmdType", "F0");
        payload.put("cmdSubType", "04");
        payload.put("contentHex", "03" + CHILD);

        SelfIotCommandDO command = new SelfIotCommandDO();
        command.setId(996L);
        command.setCommandNo("CMD-F004-BIND-3");
        command.setGatewayMac(GATEWAY);
        command.setDeviceMac(CHILD);
        command.setProtocolCommandId(1789718685L);
        command.setAction("bind_child");
        command.setAckMode(CommandAckPolicyResolver.ACK_MODE_PROGRESS);
        command.setSourceType(CommandAckPolicyResolver.SOURCE_DEBUG);
        command.setPayloadJson(JsonUtils.toJsonString(payload));
        return command;
    }
}
