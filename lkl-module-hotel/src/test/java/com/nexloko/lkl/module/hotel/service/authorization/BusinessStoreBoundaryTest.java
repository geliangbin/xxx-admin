package com.nexloko.lkl.module.hotel.service.authorization;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.nexloko.lkl.framework.common.exception.ServiceException;
import com.nexloko.lkl.framework.security.core.LoginUser;
import com.nexloko.lkl.module.hotel.controller.admin.build.vo.BuildSaveReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.device.vo.DeviceSaveReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.floor.vo.*;
import com.nexloko.lkl.module.hotel.controller.admin.roomtype.vo.RoomTypeSaveReqVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.build.BuildDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.device.DeviceDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.floor.FloorDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.roomdevicebind.RoomDeviceBindDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.roomtype.RoomTypeDO;
import com.nexloko.lkl.module.hotel.dal.mysql.build.BuildMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.device.DeviceMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.floor.FloorMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.roomdevicebind.RoomDeviceBindMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.roomtype.RoomTypeMapper;
import com.nexloko.lkl.module.hotel.service.app.floor.AppFloorServiceImpl;
import com.nexloko.lkl.module.hotel.service.app.store.AppStoreServiceImpl;
import com.nexloko.lkl.module.hotel.service.build.BuildServiceImpl;
import com.nexloko.lkl.module.hotel.service.device.DeviceServiceImpl;
import com.nexloko.lkl.module.hotel.service.floor.FloorServiceImpl;
import com.nexloko.lkl.module.hotel.service.roomtype.RoomTypeServiceImpl;
import com.nexloko.lkl.module.hotel.service.userstore.UserStoreService;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Arrays;
import java.util.Collections;

import static com.nexloko.lkl.module.hotel.enums.ErrorCodeConstants.SELF_IOT_STORE_FORBIDDEN;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/** Removing the actor-store check must expose each previously reachable foreign-store operation. */
@ExtendWith(MockitoExtension.class)
class BusinessStoreBoundaryTest {
    @Mock private UserStoreService userStoreService;
    @Mock private BuildMapper buildMapper;
    @Mock private FloorMapper floorMapper;
    @Mock private RoomTypeMapper roomTypeMapper;
    @Mock private DeviceMapper deviceMapper;
    @Mock private RoomDeviceBindMapper roomDeviceBindMapper;

    @BeforeEach
    void loginWithOneExplicitStore() {
        LoginUser actor = new LoginUser();
        actor.setId(100L);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(actor, null, Collections.emptyList()));
        lenient().when(userStoreService.getLoginAuthorizedStoreIds()).thenReturn(Collections.singletonList(47L));
        lenient().when(userStoreService.hasStorePermission(47L)).thenReturn(true);
        for (Class<?> type : Arrays.asList(DeviceDO.class, RoomDeviceBindDO.class)) {
            TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), ""), type);
        }
    }

    @AfterEach
    void logout() { SecurityContextHolder.clearContext(); }

    private <T> T inject(T service) {
        ReflectionTestUtils.setField(service, "userStoreService", userStoreService);
        return service;
    }

    private void assertForbidden(org.junit.jupiter.api.function.Executable operation) {
        assertEquals(SELF_IOT_STORE_FORBIDDEN.getCode(),
                assertThrows(ServiceException.class, operation).getCode());
    }

    @Test
    void appStorePlatformIdentityDoesNotExpandExplicitGrants() {
        AppStoreServiceImpl service = inject(new AppStoreServiceImpl());
        lenient().when(userStoreService.isPlatformRoleUser(100L)).thenReturn(true);
        assertEquals(Collections.singletonList(47L), service.getCurrentUserVisibleStoreIds());
    }

    @Test
    void appStoreEmptyGrantsRemainEmptyForPlatformIdentity() {
        AppStoreServiceImpl service = inject(new AppStoreServiceImpl());
        lenient().when(userStoreService.isPlatformRoleUser(100L)).thenReturn(true);
        when(userStoreService.getLoginAuthorizedStoreIds()).thenReturn(Collections.emptyList());
        assertEquals(Collections.emptyList(), service.getCurrentUserVisibleStoreIds());
    }

    @Test
    void appStoreMissingScopeResultCannotMeanGlobal() {
        AppStoreServiceImpl service = inject(new AppStoreServiceImpl());
        when(userStoreService.getLoginAuthorizedStoreIds()).thenReturn(null);
        assertEquals(Collections.emptyList(), service.getCurrentUserVisibleStoreIds());
    }

    private BuildServiceImpl builds() {
        BuildServiceImpl service = inject(new BuildServiceImpl());
        ReflectionTestUtils.setField(service, "buildMapper", buildMapper);
        return service;
    }

    @Test
    void buildListRejectsForeignStoreBeforeQuery() {
        assertForbidden(() -> builds().getBuildList(99L));
        verifyNoInteractions(buildMapper);
    }

    @Test
    void buildCreateRejectsForeignStoreBeforeInsert() {
        BuildSaveReqVO request = new BuildSaveReqVO();
        request.setStoreId(99L);
        assertForbidden(() -> builds().createBuild(request));
        verifyNoInteractions(buildMapper);
    }

    @Test
    void buildDeleteRejectsForeignStoreBeforeReadOrDelete() {
        assertForbidden(() -> builds().deleteBuild(5L, 99L));
        verifyNoInteractions(buildMapper);
    }

    @Test
    void authorizedBuildListRetainsOnlyRequestedStoreQuery() {
        BuildDO own = new BuildDO();
        own.setId(5L);
        own.setStoreId(47L);
        when(buildMapper.selectListByStoreId(47L)).thenReturn(Collections.singletonList(own));
        assertEquals(Collections.singletonList(own), builds().getBuildList(47L));
    }

    private FloorServiceImpl floors() {
        FloorServiceImpl service = inject(new FloorServiceImpl());
        ReflectionTestUtils.setField(service, "floorMapper", floorMapper);
        ReflectionTestUtils.setField(service, "buildMapper", buildMapper);
        return service;
    }

    @Test
    void floorCreateRejectsForeignStoreBeforeResolvingBuild() {
        FloorCreateReqVO request = new FloorCreateReqVO();
        request.setStoreId(99L);
        assertForbidden(() -> floors().createFloor(request));
        verifyNoInteractions(floorMapper, buildMapper);
    }

    @Test
    void floorLegacyCreateRejectsForeignStore() {
        FloorSaveReqVO request = new FloorSaveReqVO();
        request.setStoreId(99L);
        assertForbidden(() -> floors().createFloor(request));
        verifyNoInteractions(floorMapper, buildMapper);
    }

    @Test
    void floorLegacyBatchRejectsForeignStoreBeforeIteration() {
        FloorBatchSaveReqVO request = new FloorBatchSaveReqVO();
        request.setStoreId(99L);
        assertForbidden(() -> floors().batchAddFloors(request));
        verifyNoInteractions(floorMapper, buildMapper);
    }

    @Test
    void floorDeleteRejectsForeignStoreBeforeReadOrDelete() {
        assertForbidden(() -> floors().deleteFloor(3L, 99L));
        verifyNoInteractions(floorMapper, buildMapper);
    }

    @Test
    void floorLegacyUpdateCannotRelocateForeignFloorIntoAuthorizedStore() {
        FloorSaveReqVO request = new FloorSaveReqVO();
        request.setId(3L);
        request.setStoreId(47L);
        request.setBuildId(4L);
        request.setFloorNumber(1);
        request.setName("First floor");
        // All legacy validations pass, but the existing floor belongs to a foreign store.
        lenient().when(buildMapper.selectById(4L))
                .thenReturn(BuildDO.builder().id(4L).storeId(47L).build());
        lenient().when(floorMapper.updateById(any(FloorDO.class))).thenReturn(1);
        lenient().when(floorMapper.selectById(3L))
                .thenReturn(FloorDO.builder().id(3L).storeId(99L).build());
        assertThrows(ServiceException.class, () -> floors().updateFloor(request));
        verify(floorMapper, never()).updateById(any(FloorDO.class));
        verify(floorMapper, never()).update(isNull(), any());
    }

    @Test
    void appFloorListCannotDiscloseForeignRoomsAndLockMacs() {
        AppFloorServiceImpl service = inject(new AppFloorServiceImpl());
        ReflectionTestUtils.setField(service, "floorMapper", floorMapper);
        FloorPageReqVO request = new FloorPageReqVO();
        request.setStoreId(99L);
        assertForbidden(() -> service.getFloorList(request));
        verifyNoInteractions(floorMapper);
    }

    @Test
    void authorizedFloorDetailRetainsItsPersistedStore() {
        FloorDO own = FloorDO.builder().id(3L).storeId(47L).build();
        when(floorMapper.selectByIdAndStoreId(3L, 47L)).thenReturn(own);
        assertSame(own, floors().getFloor(3L, 47L));
    }

    @Test
    void authorizedAppFloorStoreCanReturnAnEmptyList() {
        AppFloorServiceImpl service = inject(new AppFloorServiceImpl());
        ReflectionTestUtils.setField(service, "floorMapper", floorMapper);
        ReflectionTestUtils.setField(service, "roomDeviceBindMapper", roomDeviceBindMapper);
        FloorPageReqVO request = new FloorPageReqVO();
        request.setStoreId(47L);
        when(floorMapper.selectList(request)).thenReturn(Collections.emptyList());
        when(roomDeviceBindMapper.selectActiveListByStoreId(47L)).thenReturn(Collections.emptyList());
        assertEquals(Collections.emptyList(), service.getFloorList(request));
    }

    private RoomTypeServiceImpl roomTypes() {
        RoomTypeServiceImpl service = inject(new RoomTypeServiceImpl());
        ReflectionTestUtils.setField(service, "roomTypeMapper", roomTypeMapper);
        return service;
    }

    @Test
    void roomTypeListRejectsForeignStoreBeforeQuery() {
        assertForbidden(() -> roomTypes().getRoomTypeList(99L));
        verifyNoInteractions(roomTypeMapper);
    }

    @Test
    void roomTypeUpdateRejectsForeignStoreBeforeQuery() {
        RoomTypeSaveReqVO request = new RoomTypeSaveReqVO();
        request.setId(1L);
        request.setStoreId(99L);
        assertForbidden(() -> roomTypes().updateRoomType(request));
        verifyNoInteractions(roomTypeMapper);
    }

    @Test
    void roomTypeDeleteRejectsForeignStoreBeforeQuery() {
        assertForbidden(() -> roomTypes().deleteRoomType(1L, 99L));
        verifyNoInteractions(roomTypeMapper);
    }

    @Test
    void authorizedRoomTypeListRetainsOwnStoreRows() {
        RoomTypeDO own = new RoomTypeDO();
        own.setId(1L);
        own.setStoreId(47L);
        when(roomTypeMapper.selectListByStoreId(47L)).thenReturn(Collections.singletonList(own));
        assertEquals(Collections.singletonList(own), roomTypes().getRoomTypeList(47L));
    }

    private DeviceDO device(Long id, String mac) {
        DeviceDO device = new DeviceDO();
        device.setId(id);
        device.setDeviceMac(mac);
        return device;
    }

    private DeviceServiceImpl devices() {
        DeviceServiceImpl service = inject(new DeviceServiceImpl());
        ReflectionTestUtils.setField(service, "deviceMapper", deviceMapper);
        ReflectionTestUtils.setField(service, "roomDeviceBindMapper", roomDeviceBindMapper);
        return service;
    }

    @Test
    void platformIdentityCannotUpdateForeignInventory() {
        lenient().when(userStoreService.isPlatformRoleUser(100L)).thenReturn(true);
        when(deviceMapper.selectById(1L)).thenReturn(device(1L, "AABBCCDDEE01"));
        lenient().when(roomDeviceBindMapper.selectList(any(LambdaQueryWrapper.class)))
                .thenReturn(Collections.singletonList(RoomDeviceBindDO.builder().deviceId(1L).storeId(99L).build()));
        DeviceSaveReqVO request = new DeviceSaveReqVO();
        request.setId(1L);
        assertForbidden(() -> devices().updateDevice(request));
        verify(deviceMapper, never()).updateById(any(DeviceDO.class));
    }

    @Test
    void storeScopedDeviceUpdateCannotClaimAnotherMacIdentity() {
        when(deviceMapper.selectById(1L)).thenReturn(device(1L, "AABBCCDDEE01"));
        when(roomDeviceBindMapper.selectList(any(LambdaQueryWrapper.class)))
                .thenReturn(Collections.singletonList(RoomDeviceBindDO.builder().deviceId(1L).storeId(47L).build()));
        DeviceSaveReqVO request = new DeviceSaveReqVO();
        request.setId(1L);
        request.setDeviceMac("AABBCCDDEE99");
        assertForbidden(() -> devices().updateDevice(request));
        verify(deviceMapper, never()).updateById(any(DeviceDO.class));
    }
    @Test
    void storeScopedDeviceUpdateCannotBlankItsMacIdentityWithWhitespace() {
        when(deviceMapper.selectById(1L)).thenReturn(device(1L, "AABBCCDDEE01"));
        when(roomDeviceBindMapper.selectList(any(LambdaQueryWrapper.class)))
                .thenReturn(Collections.singletonList(RoomDeviceBindDO.builder().deviceId(1L).storeId(47L).build()));
        DeviceSaveReqVO request = new DeviceSaveReqVO();
        request.setId(1L);
        request.setDeviceMac("   ");
        assertForbidden(() -> devices().updateDevice(request));
        verify(deviceMapper, never()).updateById(any(DeviceDO.class));
    }

}
