package com.nexloko.lkl.module.hotel.controller.app.device;

import com.nexloko.lkl.module.hotel.dal.dataobject.device.DeviceDO;
import com.nexloko.lkl.module.hotel.service.device.DeviceService;
import com.nexloko.lkl.module.hotel.service.version.VersionService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AppRoomDeviceFirmwareAuthorizationTest {
    @Mock private DeviceService deviceService;
    @Mock private VersionService versionService;
    @InjectMocks private AppRoomDeviceController controller;

    @Test
    void invisibleAndUnknownMacsDoNotResolveFirmware() {
        when(deviceService.getDeviceByMac("AABBCCDDEE99")).thenReturn(null);
        assertNull(controller.getLatestFirmwareVersion("AABBCCDDEE99").getData().get("version"));
        verifyNoInteractions(versionService);
    }

    @Test
    void visibleDeviceResolvesItsFirmwareNormally() {
        DeviceDO device = new DeviceDO();
        device.setHardwareVersion("01");
        when(deviceService.getDeviceByMac("AABBCCDDEE01")).thenReturn(device);
        when(versionService.getLatestReleaseVersionByDeviceModel("01")).thenReturn("1.2.3");
        assertEquals("1.2.3", controller.getLatestFirmwareVersion("AABBCCDDEE01").getData().get("version"));
    }
}
