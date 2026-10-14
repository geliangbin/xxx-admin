package com.nexloko.lkl.module.hotel.service.iot.mqtt;

import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.nexloko.lkl.module.hotel.dal.dataobject.selfiot.SelfIotDeviceEventDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.selfiot.SelfIotGatewayTopologyDO;
import com.nexloko.lkl.module.hotel.dal.mysql.iot.IotDeviceAuthMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.selfiot.SelfIotDeviceEventMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.selfiot.SelfIotGatewayTopologyMapper;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Collections;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/** Regression tests: no false Mongo errors, no silent drops, and no replay starvation. */
class SelfGatewayLockLogProjectionServiceTest {
    private static final String GATEWAY = "789F3800000D";
    private static final String LOCK = "FF27DBBB806D";
    // BLE C4/01 body: lock MAC + valid B0 acknowledgement.
    private static final String BODY = LOCK + "B0A400004300E364206ACDD204" + LOCK;

    private SelfIotDeviceEventDO event() {
        SelfIotDeviceEventDO event = new SelfIotDeviceEventDO();
        event.setId(41254L);
        event.setGatewayMac(GATEWAY);
        event.setDeviceMac(LOCK);
        event.setProductKey("e6cf1296");
        event.setLogType("C4");
        event.setLogSubType("01");
        event.setContentHex(BODY);
        event.setLockLogSyncStatus(0);
        return event;
    }

    private SelfGatewayLockLogProjectionService service(SelfIotDeviceEventMapper events,
                                                           SelfIotGatewayTopologyMapper topologies,
                                                           IotDeviceAuthMapper auth) {
        SelfGatewayLockLogProjectionService service = new SelfGatewayLockLogProjectionService();
        ReflectionTestUtils.setField(service, "eventMapper", events);
        ReflectionTestUtils.setField(service, "topologyMapper", topologies);
        ReflectionTestUtils.setField(service, "authMapper", auth);
        ReflectionTestUtils.setField(service, "failureRetrySeconds", 120L);
        ReflectionTestUtils.setField(service, "associationRetrySeconds", 300L);
        return service;
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void assertMarked(SelfIotDeviceEventMapper mapper, int expected) {
        ArgumentCaptor<LambdaUpdateWrapper<SelfIotDeviceEventDO>> wrapper =
                ArgumentCaptor.forClass((Class) LambdaUpdateWrapper.class);
        verify(mapper).update(isNull(), wrapper.capture());
        Map<String, Object> parameters = wrapper.getValue().getParamNameValuePairs();
        assertTrue(parameters.containsValue(expected), "Missing projection status " + expected + ": " + parameters);
    }

    @Test
    void missingTopologyIsRecoverableNotMongoFailure() {
        SelfIotDeviceEventMapper events = mock(SelfIotDeviceEventMapper.class);
        SelfIotGatewayTopologyMapper topologies = mock(SelfIotGatewayTopologyMapper.class);
        IotDeviceAuthMapper auth = mock(IotDeviceAuthMapper.class);
        when(topologies.selectActiveByGatewayChildMac(GATEWAY, LOCK)).thenReturn(null);

        service(events, topologies, auth).projectSafely(event());

        assertMarked(events, SelfGatewayLockLogProjectionService.STATUS_WAITING_ASSOCIATION);
        verifyNoInteractions(auth);
    }

    @Test
    void actualDataAccessFailureIsStillTechnicalRetry() {
        SelfIotDeviceEventMapper events = mock(SelfIotDeviceEventMapper.class);
        SelfIotGatewayTopologyMapper topologies = mock(SelfIotGatewayTopologyMapper.class);
        IotDeviceAuthMapper auth = mock(IotDeviceAuthMapper.class);
        SelfIotGatewayTopologyDO topology = new SelfIotGatewayTopologyDO();
        topology.setChildDeviceId(88L);
        when(topologies.selectActiveByGatewayChildMac(GATEWAY, LOCK)).thenReturn(topology);
        when(auth.selectByProductKeyAndDeviceMac("e6cf1296", GATEWAY))
                .thenThrow(new IllegalStateException("temporary SQL error"));

        service(events, topologies, auth).projectSafely(event());

        assertMarked(events, SelfGatewayLockLogProjectionService.STATUS_RETRY_FAILURE);
    }

    @Test
    void replayUsesIndependentLanesForNewAssociationAndAlertWork() {
        SelfIotDeviceEventMapper events = mock(SelfIotDeviceEventMapper.class);
        when(events.selectList(any())).thenReturn(Collections.emptyList());
        SelfGatewayLockLogProjectionService service = service(events,
                mock(SelfIotGatewayTopologyMapper.class), mock(IotDeviceAuthMapper.class));

        service.replayPending();

        // Previously the LIMIT 100 oldest failing rows could starve fresh events forever.
        verify(events, times(3)).selectList(any());
    }
}
