package com.nexloko.lkl.module.hotel.service.roomdevicebind;

import com.nexloko.lkl.framework.common.exception.ServiceException;
import com.nexloko.lkl.module.hotel.controller.admin.roomdevicebind.vo.RoomBindDeviceReqVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.device.DeviceDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.room.RoomDO;
import com.nexloko.lkl.module.hotel.dal.mysql.device.DeviceMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.room.RoomMapper;
import com.nexloko.lkl.module.hotel.service.userstore.UserStoreService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import static com.nexloko.lkl.module.hotel.enums.HotelExceptionErrorCodeConstants.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** 通用老接口同样不得以错误角色或 forceRebind 绕过网关绑定策略。 */
class RoomGatewayBindGuardTest {
    private RoomDeviceBindServiceImpl service;
    private DeviceMapper deviceMapper;
    private RoomMapper roomMapper;

    @BeforeEach
    void setup() {
        service = new RoomDeviceBindServiceImpl();
        deviceMapper = mock(DeviceMapper.class);
        roomMapper = mock(RoomMapper.class);
        UserStoreService permission = mock(UserStoreService.class);
        ReflectionTestUtils.setField(service, "deviceMapper", deviceMapper);
        ReflectionTestUtils.setField(service, "roomMapper", roomMapper);
        ReflectionTestUtils.setField(service, "userStoreService", permission);
        when(permission.hasStorePermission(35L)).thenReturn(true);
        RoomDO room = new RoomDO(); room.setId(802L); room.setStoreId(35L);
        when(roomMapper.selectByIdAndStoreIdForUpdate(802L, 35L)).thenReturn(room);
        DeviceDO gateway = new DeviceDO();
        gateway.setId(100L); gateway.setDeviceType(7);
        gateway.setHardwareVersion("50"); gateway.setDeviceMac("789F3800000B");
        when(deviceMapper.selectByDeviceMac("789F3800000B")).thenReturn(gateway);
    }

    private RoomBindDeviceReqVO req() {
        RoomBindDeviceReqVO request = new RoomBindDeviceReqVO();
        request.setStoreId(35L); request.setRoomId(802L);
        request.setDeviceMac("789F3800000B"); request.setBindRole("GATEWAY");
        request.setPositionNo(1);
        return request;
    }

    @Test
    void forceRebindGatewayIsNotAllowedInAnyRoomApi() {
        RoomBindDeviceReqVO req = req(); req.setForceRebind(true);
        assertEquals(HOTEL_ROOM_GATEWAY_547.getCode(),
                assertThrows(ServiceException.class, () -> service.bindDevice(req)).getCode());
        verify(deviceMapper, never()).lockGatewayForPhysicalBinding(100L);
    }

    @Test
    void gatewayCannotMasqueradeAsOtherDeviceRole() {
        RoomBindDeviceReqVO req = req(); req.setBindRole("MASTER_LOCK");
        assertEquals(HOTEL_ROOM_GATEWAY_550.getCode(),
                assertThrows(ServiceException.class, () -> service.bindDevice(req)).getCode());
    }

    @Test
    void gatewayCannotBindToSecondSlot() {
        RoomBindDeviceReqVO req = req(); req.setPositionNo(2);
        assertEquals(HOTEL_ROOM_GATEWAY_551.getCode(),
                assertThrows(ServiceException.class, () -> service.bindDevice(req)).getCode());
    }
}
