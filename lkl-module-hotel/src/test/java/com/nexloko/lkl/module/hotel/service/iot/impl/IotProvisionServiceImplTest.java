package com.nexloko.lkl.module.hotel.service.iot.impl;

import com.nexloko.lkl.framework.common.exception.ServiceException;
import com.nexloko.lkl.module.hotel.dal.mysql.device.DeviceMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.devicemodel.DeviceModelMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.iot.IotDeviceAuthMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.iot.IotProductMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class IotProvisionServiceImplTest {

    private static final String DEVICE_MAC = "789F3800000C";

    @Mock
    private DeviceMapper deviceMapper;
    @Mock
    private DeviceModelMapper deviceModelMapper;
    @Mock
    private IotProductMapper iotProductMapper;
    @Mock
    private IotDeviceAuthMapper iotDeviceAuthMapper;

    @InjectMocks
    private IotProvisionServiceImpl service;

    @Test
    void provisionShouldRejectFriendlyWhenDeviceDoesNotExistInBackend() {
        when(deviceMapper.selectByDeviceMac(DEVICE_MAC)).thenReturn(null);

        ServiceException ex = assertThrows(
                ServiceException.class,
                () -> service.provisionByDeviceMac(DEVICE_MAC, "127.0.0.1")
        );

        assertEquals(1_002_025_003, ex.getCode());
        assertTrue(ex.getMessage().contains("未入库或不存在"));
        assertTrue(ex.getMessage().contains("先在后台完成设备入库"));
        verifyNoInteractions(deviceModelMapper, iotProductMapper, iotDeviceAuthMapper);
    }
}
