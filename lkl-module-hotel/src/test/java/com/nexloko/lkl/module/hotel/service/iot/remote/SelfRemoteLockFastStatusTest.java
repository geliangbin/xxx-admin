package com.nexloko.lkl.module.hotel.service.iot.remote;

import com.nexloko.lkl.framework.common.util.json.JsonUtils;
import com.nexloko.lkl.module.hotel.dal.dataobject.selfiot.SelfIotCommandDO;
import com.nexloko.lkl.module.hotel.dal.mysql.selfiot.SelfIotCommandMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.selfiot.SelfIotDeviceEventMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * 状态查询优化不能把 B1、MQTT PUBACK 当成门锁的 A4/B0 执行结果。
 * 真实回执的 MAC + A4 + sequence + 01 均来自已持久化的 B0。
 */
class SelfRemoteLockFastStatusTest {
    private static final String COMMAND = "CMD-FAST-STATUS-TEST";
    private static final String LOCK = "FF27DBBB806D";
    private static final String GATEWAY = "789F3800000D";
    private SelfRemoteLockServiceImpl service;
    private SelfIotCommandMapper commands;
    private SelfIotDeviceEventMapper events;

    @BeforeEach
    void setup() {
        service = new SelfRemoteLockServiceImpl();
        commands = mock(SelfIotCommandMapper.class);
        events = mock(SelfIotDeviceEventMapper.class);
        ReflectionTestUtils.setField(service, "commandMapper", commands);
        ReflectionTestUtils.setField(service, "eventMapper", events);
        when(commands.selectByCommandNo(COMMAND)).thenReturn(confirmedCommand());
    }

    private SelfIotCommandDO confirmedCommand() {
        SelfIotCommandDO command = new SelfIotCommandDO();
        command.setCommandNo(COMMAND);
        command.setAction("remote_normal_unlock");
        command.setStatus(2);
        command.setResultCode("BLE_A4_01");
        command.setStoreId(47L);
        command.setRoomId(1223L);
        command.setGatewayMac(GATEWAY);
        command.setDeviceMac(LOCK);
        command.setCreateTime(LocalDateTime.now().minusSeconds(3));
        command.setSendTime(LocalDateTime.now().minusSeconds(2));
        Map<String, Object> metadata = new LinkedHashMap<>();
        metadata.put("bleSequence", 1143);
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("businessMetadata", metadata);
        command.setPayloadJson(JsonUtils.toJsonString(payload));
        Map<String, Object> ack = new LinkedHashMap<>();
        ack.put("contentHex", "FF27DBBB806DB0A4000477C00162106AF6AD4FFF27DBBB806D");
        command.setResultJson(JsonUtils.toJsonString(ack));
        return command;
    }

    @Test
    void fastStatusUsesStrictB0WithoutQueryingB1() {
        SelfRemoteLockStatus status = service.statusForInternalByMac(COMMAND, 47L, 1223L, LOCK, false);
        assertEquals("B0_EXECUTION_SUCCESS", status.getState());
        assertEquals("B0_A4_SEQUENCE_MAC_MATCHED", status.getConfirmationSource());
        assertTrue(status.isExecutionConfirmed());
        assertEquals("NOT_QUERIED_FAST_PATH", status.getB1CorrelationLevel());
        verifyNoInteractions(events);
    }

    @Test
    void explicitB1FollowupCanQueryAuxiliaryEvent() {
        when(events.selectList(any())).thenReturn(Collections.emptyList());
        SelfRemoteLockStatus status = service.statusForInternalByMac(COMMAND, 47L, 1223L, LOCK, true);
        assertEquals("B0_EXECUTION_SUCCESS", status.getState());
        assertEquals("B0_A4_SEQUENCE_MAC_MATCHED", status.getConfirmationSource());
        verify(events, times(1)).selectList(any());
    }

    @Test
    void defaultInternalStatusUsesNoB1Read() {
        SelfRemoteLockStatus status = service.statusForInternalByMac(COMMAND, 47L, 1223L, LOCK);
        assertEquals("B0_EXECUTION_SUCCESS", status.getState());
        assertNull(status.getNearbyB1Observed());
        assertEquals("NOT_QUERIED_FAST_PATH", status.getB1CorrelationLevel());
        verifyNoInteractions(events);
    }
}
