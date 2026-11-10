package com.nexloko.lkl.module.hotel.service.iot.appgateway;

import com.nexloko.lkl.framework.common.exception.ServiceException;
import com.nexloko.lkl.module.hotel.commont.StorePermissionHelper;
import com.nexloko.lkl.module.hotel.controller.admin.selfiot.vo.SelfIotMqttCommandReqVO;
import com.nexloko.lkl.module.hotel.controller.app.iot.gateway.vo.AppGatewayCommandReqVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.device.DeviceDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.roomdevicebind.RoomDeviceBindDO;
import com.nexloko.lkl.module.hotel.dal.mysql.device.DeviceMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.roomdevicebind.RoomDeviceBindMapper;
import com.nexloko.lkl.module.hotel.service.selfiot.SelfIotDeviceService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.test.util.ReflectionTestUtils;

import static com.nexloko.lkl.module.hotel.enums.HotelExceptionErrorCodeConstants.*;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.*;

class AppGatewayMqttCommandServiceTest {
    private AppGatewayMqttCommandService service;
    private SelfIotDeviceService commandService;
    private RoomDeviceBindMapper bindMapper;
    private StorePermissionHelper permission;

    @BeforeEach
    void setup() {
        service = new AppGatewayMqttCommandService();
        commandService = mock(SelfIotDeviceService.class);
        bindMapper = mock(RoomDeviceBindMapper.class);
        permission = mock(StorePermissionHelper.class);
        DeviceMapper deviceMapper = mock(DeviceMapper.class);
        ReflectionTestUtils.setField(service, "selfIotDeviceService", commandService);
        ReflectionTestUtils.setField(service, "roomDeviceBindMapper", bindMapper);
        ReflectionTestUtils.setField(service, "storePermissionHelper", permission);
        ReflectionTestUtils.setField(service, "deviceMapper", deviceMapper);
        when(permission.hasStorePermission(1L)).thenReturn(true);
        RoomDeviceBindDO bind = new RoomDeviceBindDO();
        bind.setId(11L); bind.setStoreId(1L); bind.setDeviceId(7L);
        bind.setDeviceType(7); bind.setDeviceMac("789F3800000D");
        when(bindMapper.selectActiveByDeviceId(7L)).thenReturn(bind);
        DeviceDO device = new DeviceDO();
        device.setId(7L); device.setDeviceType(7); device.setDeviceMac("789F3800000D");
        when(deviceMapper.selectById(7L)).thenReturn(device);
    }

    private AppGatewayCommandReqVO request(String hex) {
        AppGatewayCommandReqVO req = new AppGatewayCommandReqVO();
        req.setStoreId(1L); req.setGatewayDeviceId(7L); req.setContentHex(hex);
        return req;
    }

    @Test
    void f005SlotMacEncodesSevenBytes() {
        AppGatewayCommandReqVO req = request(null);
        req.setSlotNo(42); req.setTargetMac("AA:BB:CC:DD:EE:FF");
        service.send(0xF0, 0x05, req);
        ArgumentCaptor<SelfIotMqttCommandReqVO> capture = ArgumentCaptor.forClass(SelfIotMqttCommandReqVO.class);
        verify(commandService).sendMqttCommand(capture.capture());
        assertEquals("2AAABBCCDDEEFF", capture.getValue().getContentHex());
        assertEquals(11L, capture.getValue().getBindId());
    }

    @Test
    void f1TimeSyncHasNoClientTimePayload() {
        service.send(0xF1, 0x0A, request(null));
        ArgumentCaptor<SelfIotMqttCommandReqVO> capture = ArgumentCaptor.forClass(SelfIotMqttCommandReqVO.class);
        verify(commandService).sendMqttCommand(capture.capture());
        assertEquals("", capture.getValue().getContentHex());
        assertEquals("0A", capture.getValue().getCmdSubType());
    }

    @Test
    void f009RejectsInvalidKeyLength() {
        assertEquals(HOTEL_APP_GATEWAY_MQTT_COMMAND_370.getCode(),
                assertThrows(ServiceException.class, () -> service.send(0xF0, 0x09, request("AABB"))).getCode());
        verifyNoInteractions(commandService);
    }

    @Test
    void f004MayNotBypassPhysicalBindingBusinessService() {
        assertEquals(HOTEL_APP_GATEWAY_MQTT_COMMAND_347.getCode(),
                assertThrows(ServiceException.class, () -> service.send(0xF0, 0x04, request("01AABBCCDDEEFF"))).getCode());
        verifyNoInteractions(commandService);
    }

    @Test
    void dangerousResetNeedsExplicitConfirmation() {
        assertEquals(HOTEL_APP_GATEWAY_MQTT_COMMAND_349.getCode(),
                assertThrows(ServiceException.class, () -> service.send(0xF2, 0x11, request("01"))).getCode());
        verifyNoInteractions(commandService);
    }

    @Test
    void storeAuthorizationIsRequired() {
        when(permission.hasStorePermission(1L)).thenReturn(false);
        assertEquals(HOTEL_APP_GATEWAY_MQTT_COMMAND_352.getCode(),
                assertThrows(ServiceException.class, () -> service.send(0xF1, 0x05, request("01"))).getCode());
        verifyNoInteractions(commandService);
    }
}
