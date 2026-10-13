package com.nexloko.lkl.module.hotel.service.iot.remote;

import com.nexloko.lkl.framework.common.exception.ErrorCode;
import com.nexloko.lkl.framework.common.exception.ServiceException;
import com.nexloko.lkl.module.hotel.commont.StorePermissionHelper;
import com.nexloko.lkl.module.hotel.controller.admin.iot.LklGatewayMqttController;
import com.nexloko.lkl.module.hotel.controller.admin.iot.vo.SelfRemoteUnlockReqVO;
import com.nexloko.lkl.module.hotel.service.iot.status.GatewayOnlineGuardService;
import com.nexloko.lkl.module.hotel.enums.IotMqttErrorCodeConstants;
import com.nexloko.lkl.module.hotel.dal.mysql.selfiot.SelfRemoteLockMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.selfiot.SelfRemoteLockSequenceMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.store.StoreMapper;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import static com.nexloko.lkl.module.hotel.enums.SelfRemoteUnlockErrorCodeConstants.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static com.nexloko.lkl.framework.common.exception.util.ServiceExceptionUtil.exception;

/** 错误码独立性、固定提示、服务入口与协议错误分支回归测试。 */
class SelfRemoteUnlockErrorCodeTest {

    @Test
    void codesMustBeUniqueAndInReservedRange() throws Exception {
        Set<Integer> seen = new HashSet<>();
        for (Field field : com.nexloko.lkl.module.hotel.enums.SelfRemoteUnlockErrorCodeConstants.class.getFields()) {
            if (!Modifier.isStatic(field.getModifiers()) || !ErrorCode.class.equals(field.getType())) continue;
            ErrorCode error = (ErrorCode) field.get(null);
            assertTrue(error.getCode() >= 1_002_025_101 && error.getCode() <= 1_002_025_139);
            assertTrue(seen.add(error.getCode()), "duplicate code: " + field.getName());
            assertNotNull(error.getMsg());
            assertFalse(error.getMsg().isEmpty());
            assertFalse(error.getMsg().contains("Exception"));
        }
        assertTrue(seen.size() >= 25);
    }

    @Test
    void invalidStoreIdGetsBusinessCodeNotRawRuntimeException() {
        SelfRemoteLockServiceImpl service = new SelfRemoteLockServiceImpl();
        assertError(REMOTE_UNLOCK_STORE_ID_INVALID, () -> service.listRoomDevices(null, 1L));
        assertError(REMOTE_UNLOCK_STORE_ID_INVALID, () -> service.unlock(0L, 1L, 1L, false));
    }

    @Test
    void noStoreAccessAndInvalidRoomGetDistinctCodes() {
        SelfRemoteLockServiceImpl service = new SelfRemoteLockServiceImpl();
        StorePermissionHelper scope = mock(StorePermissionHelper.class);
        ReflectionTestUtils.setField(service, "scope", scope);
        assertError(REMOTE_UNLOCK_STORE_FORBIDDEN, () -> service.listRoomDevices(5L, 1L));
        when(scope.hasStorePermission(5L)).thenReturn(true);
        assertError(REMOTE_UNLOCK_ROOM_ID_INVALID, () -> service.listRoomDevices(5L, 0L));
        assertError(REMOTE_UNLOCK_LOCK_ID_INVALID, () -> service.unlock(5L, 1L, 0L, false));
        assertError(REMOTE_UNLOCK_ROOM_IDS_INVALID, () -> service.listRoomAvailability(5L,
                IntStream.range(0, 201).mapToObj(i -> (long) i).collect(Collectors.toList())));
    }

    @Test
    void noBindingAndBleOfflineDoNotLeakInternalException() {
        SelfRemoteLockServiceImpl service = new SelfRemoteLockServiceImpl();
        StorePermissionHelper scope = mock(StorePermissionHelper.class);
        SelfRemoteLockMapper mapper = mock(SelfRemoteLockMapper.class);
        ReflectionTestUtils.setField(service, "scope", scope);
        ReflectionTestUtils.setField(service, "selfRemoteLockMapper", mapper);
        ReflectionTestUtils.setField(service, "storeMapper", mock(StoreMapper.class));
        when(scope.hasStorePermission(5L)).thenReturn(true);
        when(mapper.selectRoomCandidates(5L, 10L)).thenReturn(Collections.emptyList());
        assertError(REMOTE_UNLOCK_TOPOLOGY_NOT_READY, () -> service.unlock(5L, 10L, 99L, false));

        SelfRemoteLockView row = new SelfRemoteLockView();
        row.setLockDeviceId(99L);
        row.setLockOnline(0);
        row.setLockLastSeenTime(LocalDateTime.now().minusHours(1));
        when(mapper.selectRoomCandidates(5L, 10L)).thenReturn(Arrays.asList(row));
        assertError(REMOTE_UNLOCK_BLE_OFFLINE, () -> service.unlock(5L, 10L, 99L, false));
    }

    @Test
    void sequenceAndProtocolRejectInvalidInputsWithBusinessCodes() {
        SelfRemoteLockSequenceService sequence = new SelfRemoteLockSequenceService();
        ReflectionTestUtils.setField(sequence, "mapper", mock(SelfRemoteLockSequenceMapper.class));
        assertError(REMOTE_UNLOCK_ROOM_SEQUENCE_FAILED, () -> sequence.nextSequenceHex(0L, 10L));
        assertError(REMOTE_UNLOCK_ROOM_SEQUENCE_FAILED, () -> sequence.nextSequenceHex(5L, 10L));
        assertError(REMOTE_UNLOCK_PROTOCOL_INVALID,
                () -> BleA4UnlockCodec.build("INVALID", "AABBCCDDEEFF", 1, 1791772080L, 10, false, 0, 0, 0));
        assertError(REMOTE_UNLOCK_PROTOCOL_INVALID, () -> BleLockReplyCodec.parseHex("NOTHEX"));
    }

    @Test
    void onlineGuardErrorsAreMappedToRemoteUnlockCodes() {
        SelfRemoteLockServiceImpl service = new SelfRemoteLockServiceImpl();
        GatewayOnlineGuardService guard = mock(GatewayOnlineGuardService.class);
        ReflectionTestUtils.setField(service, "onlineGuard", guard);
        when(guard.requireOnline("product", "AABBCCDDEEFF"))
                .thenThrow(exception(IotMqttErrorCodeConstants.IOT_GATEWAY_OFFLINE, "AABBCCDDEEFF", "offline"));
        assertError(REMOTE_UNLOCK_GATEWAY_OFFLINE,
                () -> ReflectionTestUtils.invokeMethod(service, "requireGatewayOnline", "product", "AABBCCDDEEFF"));
    }

    @Test
    void apiFallbackMustHideUnexpectedTechnicalException() {
        LklGatewayMqttController controller = new LklGatewayMqttController();
        SelfRemoteLockService remote = mock(SelfRemoteLockService.class);
        ReflectionTestUtils.setField(controller, "selfRemoteLockService", remote);
        SelfRemoteUnlockReqVO req = new SelfRemoteUnlockReqVO();
        req.setStoreId(5L);
        req.setRoomId(10L);
        req.setLockDeviceId(99L);
        when(remote.unlock(5L, 10L, 99L, false))
                .thenThrow(new IllegalStateException("sensitive connection and SQL details"));
        assertError(REMOTE_UNLOCK_INTERNAL_ERROR, () -> controller.remoteLockOpen(req));
        when(remote.unlock(5L, 10L, 99L, false))
                .thenThrow(exception(REMOTE_UNLOCK_TOO_FREQUENT));
        assertError(REMOTE_UNLOCK_TOO_FREQUENT, () -> controller.remoteLockOpen(req));
    }

    private static void assertError(ErrorCode code, org.junit.jupiter.api.function.Executable call) {
        ServiceException ex = assertThrows(ServiceException.class, call);
        assertEquals(code.getCode(), ex.getCode());
        assertEquals(code.getMsg(), ex.getMessage());
    }
}
