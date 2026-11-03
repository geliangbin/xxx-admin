package com.nexloko.lkl.module.hotel.service.device;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.nexloko.lkl.framework.common.exception.ServiceException;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.security.core.LoginUser;
import com.nexloko.lkl.module.hotel.controller.admin.device.vo.DevicePageReqVO;
import com.nexloko.lkl.module.hotel.controller.app.device.vo.DeviceBindOptionRespVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.device.DeviceDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.room.RoomDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.roomdevicebind.RoomDeviceBindDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.store.StoreDO;
import com.nexloko.lkl.module.hotel.dal.mysql.device.DeviceMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.room.RoomMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.roomdevicebind.RoomDeviceBindMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.store.StoreMapper;
import com.nexloko.lkl.module.hotel.service.userstore.UserStoreService;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.Arrays;
import java.util.Collections;

import static com.nexloko.lkl.module.hotel.enums.ErrorCodeConstants.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class DeviceStoreVisibilityTest {
    @Mock private DeviceMapper deviceMapper;
    @Mock private RoomDeviceBindMapper roomDeviceBindMapper;
    @Mock private StoreMapper storeMapper;
    @Mock private RoomMapper roomMapper;
    @Mock private UserStoreService userStoreService;
    @InjectMocks private DeviceServiceImpl service;

    @BeforeEach
    void login() {
        LoginUser actor = new LoginUser();
        actor.setId(100L);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(actor, null, Collections.emptyList()));
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), ""), DeviceDO.class);
    }

    @AfterEach
    void logout() {
        SecurityContextHolder.clearContext();
    }

    private DeviceDO device(long id) {
        DeviceDO device = new DeviceDO();
        device.setId(id);
        device.setDeviceMac("AABBCCDDEE0" + id);
        return device;
    }

    private RoomDeviceBindDO bind(long deviceId, long storeId, long roomId) {
        return RoomDeviceBindDO.builder().deviceId(deviceId).storeId(storeId).roomId(roomId).build();
    }

    @Test
    void storeUserCannotReadUnownedUnboundInventory() {
        assertTrue(service.getAvailableDeviceList(new DevicePageReqVO()).isEmpty());
        verifyNoInteractions(deviceMapper, roomDeviceBindMapper);
    }

    @Test
    void missingStoreGrantsReturnNoPageWithoutAnInventoryQuery() {
        when(userStoreService.getLoginAuthorizedStoreIds()).thenReturn(Collections.emptyList());
        assertTrue(service.getDevicePage(new DevicePageReqVO()).getList().isEmpty());
        verifyNoInteractions(deviceMapper, roomDeviceBindMapper);
    }

    @Test
    void anonymousServiceReadDoesNotBecomeGlobalInventory() {
        SecurityContextHolder.clearContext();
        assertTrue(service.getDevicePage(new DevicePageReqVO()).getList().isEmpty());
        verifyNoInteractions(deviceMapper, roomDeviceBindMapper);
    }

    @Test
    void storeDevicePageRequiresAnActiveBindingInAssignedStores() {
        when(userStoreService.getLoginAuthorizedStoreIds()).thenReturn(Arrays.asList(47L, 51L));
        when(deviceMapper.selectPage(any(DevicePageReqVO.class), any(LambdaQueryWrapper.class)))
                .thenReturn(new PageResult<>(Collections.singletonList(device(1L)), 1L));
        assertEquals(1L, service.getDevicePage(new DevicePageReqVO()).getTotal());
        verify(deviceMapper).selectPage(any(DevicePageReqVO.class), argThat(wrapper -> {
            String sql = wrapper.getSqlSegment();
            return sql.contains("h_room_device_bind") && sql.contains("store_id IN (47,51)")
                    && sql.contains("scope_bind.deleted = 0")
                    && sql.contains("scope_bind.device_id = h_device.id");
        }));
        verify(deviceMapper, never()).selectPage(any(DevicePageReqVO.class));
    }

    @Test
    void bindOptionsShowOnlyAuthorizedLocationsEvenForStaleOrInconsistentResults() {
        when(userStoreService.getLoginAuthorizedStoreIds()).thenReturn(Collections.singletonList(47L));
        when(deviceMapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(Arrays.asList(device(1), device(2)));
        when(roomDeviceBindMapper.selectActiveByDeviceId(1L)).thenReturn(bind(1, 47, 7));
        when(roomDeviceBindMapper.selectActiveByDeviceId(2L)).thenReturn(bind(2, 99, 9));
        when(userStoreService.hasStorePermission(47L)).thenReturn(true);
        StoreDO ownStore = new StoreDO();
        ownStore.setId(47L);
        ownStore.setName("Authorized");
        when(storeMapper.selectById(47L)).thenReturn(ownStore);
        RoomDO ownRoom = new RoomDO();
        ownRoom.setId(7L);
        ownRoom.setStoreId(47L);
        ownRoom.setNickNum("701");
        when(roomMapper.selectById(7L)).thenReturn(ownRoom);

        DeviceBindOptionRespVO result = service.getDeviceBindOptionList(new DevicePageReqVO());

        assertTrue(result.getAvailableDevices().isEmpty());
        assertEquals(1, result.getBoundDevices().size());
        assertEquals(1L, result.getBoundDevices().get(0).getId());
        assertEquals("Authorized/701", result.getBoundDevices().get(0).getBindLocation());
        verify(storeMapper, never()).selectById(99L);
        verify(roomMapper, never()).selectById(9L);
        verify(deviceMapper, never()).selectAvailableList(any());
        verify(deviceMapper, never()).selectBindedList(any());
    }

    @Test
    void superAdministratorRetainsGlobalInventoryLists() {
        when(userStoreService.hasGlobalStoreAccess()).thenReturn(true);
        when(deviceMapper.selectAvailableList(any())).thenReturn(Collections.singletonList(device(1)));
        when(deviceMapper.selectBindedList(any())).thenReturn(Collections.emptyList());
        DeviceBindOptionRespVO result = service.getDeviceBindOptionList(new DevicePageReqVO());
        assertEquals(1, result.getAvailableDevices().size());
        verify(userStoreService, never()).getLoginAuthorizedStoreIds();
    }

    @Test
    void staleRoomReferenceCannotRevealAnotherStoresRoomName() {
        when(userStoreService.getLoginAuthorizedStoreIds()).thenReturn(Collections.singletonList(47L));
        when(deviceMapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(Collections.singletonList(device(1)));
        when(roomDeviceBindMapper.selectActiveByDeviceId(1L)).thenReturn(bind(1, 47, 9));
        when(userStoreService.hasStorePermission(47L)).thenReturn(true);
        RoomDO foreignRoom = new RoomDO();
        foreignRoom.setId(9L);
        foreignRoom.setStoreId(99L);
        foreignRoom.setNickNum("Secret foreign room");
        when(roomMapper.selectById(9L)).thenReturn(foreignRoom);
        DeviceBindOptionRespVO result = service.getDeviceBindOptionList(new DevicePageReqVO());
        assertEquals(1, result.getBoundDevices().size());
        assertNull(result.getBoundDevices().get(0).getBindLocation());
    }

    @Test
    void foreignAndUnboundDeviceIdsAreNotReadable() {
        when(roomDeviceBindMapper.selectActiveByDeviceId(2L)).thenReturn(bind(2, 99, 9));
        assertEquals(DEVICE_NOT_EXISTS.getCode(),
                assertThrows(ServiceException.class, () -> service.getDevice(2L)).getCode());
        assertEquals(DEVICE_NOT_EXISTS.getCode(),
                assertThrows(ServiceException.class, () -> service.getDevice(3L)).getCode());
        verifyNoInteractions(deviceMapper);
    }

    @Test
    void assignedBoundDeviceIdRemainsReadable() {
        when(roomDeviceBindMapper.selectActiveByDeviceId(1L)).thenReturn(bind(1, 47, 7));
        when(userStoreService.hasStorePermission(47L)).thenReturn(true);
        DeviceDO device = device(1);
        when(deviceMapper.selectById(1L)).thenReturn(device);
        assertSame(device, service.getDevice(1L));
    }

    @Test
    void modelLookupCannotUseForeignStoreOrUnboundInventoryFallback() {
        assertEquals(SELF_IOT_STORE_FORBIDDEN.getCode(), assertThrows(ServiceException.class,
                () -> service.getDeviceModelByMac(99L, "AABBCCDDEEFF", 1)).getCode());
        when(userStoreService.hasStorePermission(47L)).thenReturn(true);
        assertEquals(DEVICE_NOT_EXISTS.getCode(), assertThrows(ServiceException.class,
                () -> service.getDeviceModelByMac(47L, "AABBCCDDEEFF", 1)).getCode());
        verifyNoInteractions(deviceMapper);
    }
}
