package com.nexloko.lkl.module.hotel.service.storegateway;

import com.nexloko.lkl.framework.common.exception.ServiceException;
import com.nexloko.lkl.module.hotel.controller.admin.storegateway.vo.RoomGatewayBindReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.roomdevicebind.vo.RoomBindDeviceReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.roomdevicebind.vo.RoomUnbindDeviceReqVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.device.DeviceDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.room.RoomDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.roomdevicebind.RoomDeviceBindDO;
import com.nexloko.lkl.module.hotel.dal.mysql.device.DeviceMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.room.RoomMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.roomdevicebind.RoomDeviceBindMapper;
import com.nexloko.lkl.module.hotel.service.roomdevicebind.RoomDeviceBindService;
import com.nexloko.lkl.module.hotel.service.userstore.UserStoreService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.test.util.ReflectionTestUtils;

import static com.nexloko.lkl.module.hotel.enums.HotelExceptionErrorCodeConstants.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** 固定房间网关归属不绕过原房间绑定主链路及权限校验。 */
class RoomGatewayBindServiceTest {
    private StoreGatewayPositionManageService service;
    private RoomMapper roomMapper;
    private DeviceMapper deviceMapper;
    private RoomDeviceBindMapper bindMapper;
    private RoomDeviceBindService bindService;
    private UserStoreService userStoreService;

    @BeforeEach
    void init() {
        service = new StoreGatewayPositionManageService();
        roomMapper = mock(RoomMapper.class);
        deviceMapper = mock(DeviceMapper.class);
        bindMapper = mock(RoomDeviceBindMapper.class);
        bindService = mock(RoomDeviceBindService.class);
        userStoreService = mock(UserStoreService.class);
        ReflectionTestUtils.setField(service, "roomMapper", roomMapper);
        ReflectionTestUtils.setField(service, "deviceMapper", deviceMapper);
        ReflectionTestUtils.setField(service, "bindMapper", bindMapper);
        ReflectionTestUtils.setField(service, "roomDeviceBindService", bindService);
        ReflectionTestUtils.setField(service, "userStoreService", userStoreService);
        when(userStoreService.hasStorePermission(35L)).thenReturn(true);
        RoomDO room = new RoomDO(); room.setId(802L); room.setStoreId(35L);
        when(roomMapper.selectById(802L)).thenReturn(room);
        DeviceDO wifiGateway = new DeviceDO();
        wifiGateway.setId(100L); wifiGateway.setDeviceType(7);
        wifiGateway.setHardwareVersion("50"); wifiGateway.setDeviceMac("789F3800000B");
        when(deviceMapper.selectById(100L)).thenReturn(wifiGateway);
    }

    private RoomGatewayBindReqVO req() {
        RoomGatewayBindReqVO req = new RoomGatewayBindReqVO();
        req.setStoreId(35L); req.setRoomId(802L); req.setDeviceId(100L);
        return req;
    }

    @Test
    void bindWifiGatewayDelegatesToSafeRoomBindingWithoutForceOrMqtt() {
        service.bindRoom(req());
        ArgumentCaptor<RoomBindDeviceReqVO> capture = ArgumentCaptor.forClass(RoomBindDeviceReqVO.class);
        verify(bindService).bindDevice(capture.capture());
        RoomBindDeviceReqVO args = capture.getValue();
        assertEquals(35L, args.getStoreId());
        assertEquals(802L, args.getRoomId());
        assertEquals("789F3800000B", args.getDeviceMac());
        assertEquals("GATEWAY", args.getBindRole());
        assertEquals(1, args.getPositionNo());
        assertFalse(Boolean.TRUE.equals(args.getForceRebind()));
    }

    @Test
    void unauthorizedStoreIsRejectedBeforeRoomOrDeviceQuery() {
        when(userStoreService.hasStorePermission(35L)).thenReturn(false);
        assertEquals(HOTEL_STORE_GATEWAY_POSITION_MANAGE_181.getCode(),
                assertThrows(ServiceException.class, () -> service.bindRoom(req())).getCode());
        verifyNoInteractions(roomMapper, deviceMapper, bindService);
    }

    @Test
    void mismatchedRoomStoreIsRejected() {
        RoomDO anotherStoreRoom = new RoomDO(); anotherStoreRoom.setId(802L); anotherStoreRoom.setStoreId(99L);
        when(roomMapper.selectById(802L)).thenReturn(anotherStoreRoom);
        assertEquals(HOTEL_ROOM_GATEWAY_545.getCode(),
                assertThrows(ServiceException.class, () -> service.bindRoom(req())).getCode());
        verifyNoInteractions(bindService);
    }

    @Test
    void nonGatewayDeviceIsRejectedEvenIfRequestSuppliesGatewayId() {
        DeviceDO lock = new DeviceDO(); lock.setId(100L); lock.setDeviceType(1);
        lock.setDeviceMac("789F3800000B");
        when(deviceMapper.selectById(100L)).thenReturn(lock);
        assertEquals(HOTEL_ROOM_GATEWAY_546.getCode(),
                assertThrows(ServiceException.class, () -> service.bindRoom(req())).getCode());
        verifyNoInteractions(bindService);
    }

    @Test
    void staleRoomBindCannotUnbindDifferentRoom() {
        RoomDeviceBindDO bound = new RoomDeviceBindDO();
        bound.setId(99L); bound.setRoomId(803L); bound.setStoreId(35L);
        bound.setDeviceType(7); bound.setBindRole("GATEWAY"); bound.setDeleted(false);
        when(bindMapper.selectById(99L)).thenReturn(bound);
        assertEquals(HOTEL_ROOM_GATEWAY_548.getCode(),
                assertThrows(ServiceException.class, () -> service.unbindRoom(35L, 802L, 99L)).getCode());
        verifyNoInteractions(bindService);
    }

    @Test
    void unbindUsesExactBindIdAndServerSideChildProtection() {
        RoomDeviceBindDO bound = new RoomDeviceBindDO();
        bound.setId(99L); bound.setRoomId(802L); bound.setStoreId(35L);
        bound.setDeviceType(7); bound.setBindRole("GATEWAY"); bound.setDeleted(false);
        when(bindMapper.selectById(99L)).thenReturn(bound);
        service.unbindRoom(35L, 802L, 99L);
        ArgumentCaptor<RoomUnbindDeviceReqVO> capture = ArgumentCaptor.forClass(RoomUnbindDeviceReqVO.class);
        verify(bindService).unbindDevice(capture.capture());
        assertEquals(99L, capture.getValue().getBindId());
        assertEquals(35L, capture.getValue().getStoreId());
        assertEquals(802L, capture.getValue().getRoomId());
        assertEquals("GATEWAY", capture.getValue().getBindRole());
    }
}
