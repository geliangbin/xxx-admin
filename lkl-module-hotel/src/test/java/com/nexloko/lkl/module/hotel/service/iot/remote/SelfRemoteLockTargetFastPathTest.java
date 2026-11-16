package com.nexloko.lkl.module.hotel.service.iot.remote;

import com.nexloko.lkl.framework.common.exception.ServiceException;
import com.nexloko.lkl.module.hotel.dal.mysql.selfiot.SelfRemoteLockMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Collections;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** 只解析目标门锁，不能因同房间另一门锁在线而越权或误开。 */
class SelfRemoteLockTargetFastPathTest {
    private SelfRemoteLockServiceImpl service;
    private SelfRemoteLockMapper mapper;

    @BeforeEach
    void setup() {
        service = new SelfRemoteLockServiceImpl();
        mapper = mock(SelfRemoteLockMapper.class);
        ReflectionTestUtils.setField(service, "selfRemoteLockMapper", mapper);
        ReflectionTestUtils.setField(service, "lockAliveSeconds", 420L);
    }

    private SelfRemoteLockView device(Long lockId, int online, LocalDateTime lastSeen) {
        SelfRemoteLockView row = new SelfRemoteLockView();
        row.setLockDeviceId(lockId);
        row.setGatewayDeviceId(7L);
        row.setGatewayMac("789F3800000D");
        row.setLockMac("FF27DBBB806D");
        row.setLockOnline(online);
        row.setLockLastSeenTime(lastSeen);
        return row;
    }

    private SelfRemoteLockView lookup() {
        return ReflectionTestUtils.invokeMethod(service, "selectUnlockTarget", 47L, 1223L, 100L);
    }

    @Test
    void selectsOnlyRequestedLiveLockAndDoesNotReadOtherServices() {
        SelfRemoteLockView target = device(100L, 1, LocalDateTime.now());
        when(mapper.selectUnlockTargetCandidates(47L, 1223L, 100L)).thenReturn(Arrays.asList(
                device(101L, 0, LocalDateTime.now().minusMinutes(15)), target));
        assertSame(target, lookup());
        verify(mapper, times(1)).selectUnlockTargetCandidates(47L, 1223L, 100L);
    }

    @Test
    void rejectsDuplicatePhysicalTopology() {
        when(mapper.selectUnlockTargetCandidates(47L, 1223L, 100L)).thenReturn(Arrays.asList(
                device(100L, 1, LocalDateTime.now()), device(100L, 1, LocalDateTime.now())));
        assertThrows(ServiceException.class, this::lookup);
    }

    @Test
    void refusesOfflineOrStaleBle() {
        when(mapper.selectUnlockTargetCandidates(47L, 1223L, 100L)).thenReturn(
                Collections.singletonList(device(100L, 0, LocalDateTime.now())));
        assertThrows(ServiceException.class, this::lookup);
        when(mapper.selectUnlockTargetCandidates(47L, 1223L, 100L)).thenReturn(
                Collections.singletonList(device(100L, 1, LocalDateTime.now().minusMinutes(9))));
        assertThrows(ServiceException.class, this::lookup);
    }

    @Test
    void refusesBadGatewayMac() {
        SelfRemoteLockView malformed = device(100L, 1, LocalDateTime.now());
        malformed.setGatewayMac("BAD");
        when(mapper.selectUnlockTargetCandidates(47L, 1223L, 100L)).thenReturn(Collections.singletonList(malformed));
        assertThrows(ServiceException.class, this::lookup);
    }
}
