package com.nexloko.lkl.module.hotel.service.iot.debug;

import com.nexloko.lkl.module.hotel.controller.admin.iot.vo.LklGatewayOtaFirmwareOptionRespVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.device.DeviceDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.version.VersionDO;
import com.nexloko.lkl.module.hotel.dal.mysql.device.DeviceMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.version.VersionMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class GatewayOtaFirmwareDebugServiceTest {

    private static final String GATEWAY = "789F3800000C";

    @Mock private DeviceMapper deviceMapper;
    @Mock private VersionMapper versionMapper;
    @InjectMocks private GatewayOtaFirmwareDebugService service;

    @Test
    void shouldListCompatibleVersionManagementFirmwareAndGeneratePreviewByte() {
        DeviceDO gateway = gateway();
        VersionDO firmware = firmware(63L, "0B", "25", "10", "https://fw.example.com/gw-0B.bin");
        when(deviceMapper.selectByDeviceMac(GATEWAY)).thenReturn(gateway);
        when(versionMapper.selectGatewayOtaEnabledList(37L, 7, "10")).thenReturn(List.of(firmware));

        List<LklGatewayOtaFirmwareOptionRespVO> rows = service.listOptions(GATEWAY);

        assertEquals(1, rows.size());
        assertEquals(63L, rows.get(0).getVersionId());
        assertEquals("0B", rows.get(0).getFirmwareVersion());
        assertEquals("25", rows.get(0).getProtocolVersion());
        assertEquals("25", rows.get(0).getContentHex());
        assertTrue(Boolean.TRUE.equals(rows.get(0).getSelectable()));
    }

    @Test
    void publishMustReloadVersionByIdAndRejectMissingUrl() {
        DeviceDO gateway = gateway();
        VersionDO firmware = firmware(63L, "0B", "25", "10", null);
        when(deviceMapper.selectByDeviceMac(GATEWAY)).thenReturn(gateway);
        when(versionMapper.selectEnabledById(63L)).thenReturn(firmware);

        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> service.resolveForPublish(GATEWAY, 63L));

        assertTrue(error.getMessage().contains("下载URL"));
    }

    @Test
    void optionMustBeDisabledWhenProtocolCannotFitF109OneByte() {
        DeviceDO gateway = gateway();
        VersionDO firmware = firmware(63L, "0B", "2234", "10", "https://fw.example.com/gw-0B.bin");
        when(deviceMapper.selectByDeviceMac(GATEWAY)).thenReturn(gateway);
        when(versionMapper.selectGatewayOtaEnabledList(37L, 7, "10")).thenReturn(List.of(firmware));

        LklGatewayOtaFirmwareOptionRespVO option = service.listOptions(GATEWAY).get(0);

        assertFalse(Boolean.TRUE.equals(option.getSelectable()));
        assertTrue(option.getUnavailableReason().contains("1字节"));
    }

    @Test
    void publishMustRejectFirmwareFromOtherGatewayModel() {
        DeviceDO gateway = gateway();
        VersionDO firmware = firmware(63L, "0B", "25", "10", "https://fw.example.com/gw-0B.bin");
        firmware.setModelId(99L);
        when(deviceMapper.selectByDeviceMac(GATEWAY)).thenReturn(gateway);
        when(versionMapper.selectEnabledById(63L)).thenReturn(firmware);

        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> service.resolveForPublish(GATEWAY, 63L));

        assertTrue(error.getMessage().contains("modelId"));
    }

    private DeviceDO gateway() {
        DeviceDO gateway = new DeviceDO();
        gateway.setDeviceMac(GATEWAY);
        gateway.setDeviceType(7);
        gateway.setModelId(37L);
        gateway.setHardwareVersion("10");
        gateway.setDeleted(false);
        return gateway;
    }

    private VersionDO firmware(Long id, String version, String protocol, String hardware, String url) {
        VersionDO firmware = new VersionDO();
        firmware.setId(id);
        firmware.setFileType(1);
        firmware.setStatus(1);
        firmware.setDeviceType(7);
        firmware.setModelId(37L);
        firmware.setDeviceModel(hardware);
        firmware.setAlias("EPD37");
        firmware.setVersion(version);
        firmware.setProtocol(protocol);
        firmware.setReleaseType("release");
        firmware.setUrl(url);
        return firmware;
    }
}
