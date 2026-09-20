package com.nexloko.lkl.module.hotel.service.iot.status;

import com.nexloko.lkl.framework.common.exception.ServiceException;
import com.nexloko.lkl.module.hotel.dal.dataobject.device.DeviceDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.iot.IotDeviceSessionDO;
import com.nexloko.lkl.module.hotel.dal.mysql.device.DeviceMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.iot.IotDeviceSessionMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class GatewayOnlineGuardServiceTest {

    private static final String PRODUCT_KEY = "e6cf1296";
    private static final String GATEWAY_MAC = "789F3800000C";

    @Mock
    private DeviceMapper deviceMapper;

    @Mock
    private IotDeviceSessionMapper iotDeviceSessionMapper;

    @InjectMocks
    private GatewayOnlineGuardService service;

    private void mockGatewayExists() {
        DeviceDO device = new DeviceDO();
        device.setId(1001L);
        device.setDeviceMac(GATEWAY_MAC);
        when(deviceMapper.selectByDeviceMac(GATEWAY_MAC)).thenReturn(device);
    }

    @Test
    void queryShouldReturnNotFoundBeforeCheckingSessionWhenGatewayIsNotInStock() {
        when(deviceMapper.selectByDeviceMac(GATEWAY_MAC)).thenReturn(null);

        GatewayOnlineGuardService.GatewayOnlineSnapshot snapshot =
                service.query(PRODUCT_KEY, GATEWAY_MAC);

        assertFalse(snapshot.isDeviceFound());
        assertFalse(snapshot.isSessionFound());
        assertFalse(snapshot.isOnline());
        assertEquals("GATEWAY_NOT_FOUND", snapshot.getStatusCode());
        assertTrue(snapshot.getStatusMessage().contains("不存在"));
        verifyNoInteractions(iotDeviceSessionMapper);
    }

    @Test
    void queryShouldReturnOnlineWhenEmqxSessionIsOnline() {
        mockGatewayExists();
        IotDeviceSessionDO session = new IotDeviceSessionDO();
        session.setProductKey(PRODUCT_KEY);
        session.setDeviceMac(GATEWAY_MAC);
        session.setClientId(PRODUCT_KEY + "." + GATEWAY_MAC);
        session.setOnlineStatus(1);
        session.setLastSeenAt(LocalDateTime.now());

        when(iotDeviceSessionMapper.selectByProductKeyAndDeviceMac(PRODUCT_KEY, GATEWAY_MAC))
                .thenReturn(session);

        GatewayOnlineGuardService.GatewayOnlineSnapshot snapshot =
                service.query(PRODUCT_KEY, GATEWAY_MAC);

        assertTrue(snapshot.isDeviceFound());
        assertEquals(1001L, snapshot.getDeviceId());
        assertTrue(snapshot.isSessionFound());
        assertTrue(snapshot.isOnline());
        assertEquals("ONLINE", snapshot.getStatusCode());
        assertEquals(GATEWAY_MAC, snapshot.getGatewayMac());
    }

    @Test
    void queryShouldFailCloseWhenSessionDoesNotExist() {
        mockGatewayExists();
        when(iotDeviceSessionMapper.selectByProductKeyAndDeviceMac(PRODUCT_KEY, GATEWAY_MAC))
                .thenReturn(null);

        GatewayOnlineGuardService.GatewayOnlineSnapshot snapshot =
                service.query(PRODUCT_KEY, GATEWAY_MAC);

        assertFalse(snapshot.isSessionFound());
        assertFalse(snapshot.isOnline());
        assertEquals("SESSION_NOT_FOUND", snapshot.getStatusCode());
    }

    @Test
    void requireOnlineShouldThrowNotInStockErrorBeforeOfflineError() {
        when(deviceMapper.selectByDeviceMac(GATEWAY_MAC)).thenReturn(null);

        ServiceException ex = assertThrows(
                ServiceException.class,
                () -> service.requireOnline(PRODUCT_KEY, GATEWAY_MAC)
        );

        assertEquals(1_002_025_050, ex.getCode());
        assertTrue(ex.getMessage().contains(GATEWAY_MAC));
        assertTrue(ex.getMessage().contains("未入库或不存在"));
        verifyNoInteractions(iotDeviceSessionMapper);
    }

    @Test
    void requireOnlineShouldThrowSystemErrorCodeWhenGatewayOffline() {
        mockGatewayExists();
        IotDeviceSessionDO session = new IotDeviceSessionDO();
        session.setProductKey(PRODUCT_KEY);
        session.setDeviceMac(GATEWAY_MAC);
        session.setClientId(PRODUCT_KEY + "." + GATEWAY_MAC);
        session.setOnlineStatus(0);

        when(iotDeviceSessionMapper.selectByProductKeyAndDeviceMac(PRODUCT_KEY, GATEWAY_MAC))
                .thenReturn(session);

        ServiceException ex = assertThrows(
                ServiceException.class,
                () -> service.requireOnline(PRODUCT_KEY, GATEWAY_MAC)
        );

        assertEquals(1_002_025_049, ex.getCode());
        assertTrue(ex.getMessage().contains(GATEWAY_MAC));
        assertTrue(ex.getMessage().contains("禁止下发指令"));
    }
}
