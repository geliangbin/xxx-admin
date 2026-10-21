package com.nexloko.lkl.module.hotel.service.storegateway;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.nexloko.lkl.module.hotel.controller.admin.storegateway.vo.StoreGatewayCandidateRespVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.device.DeviceDO;
import com.nexloko.lkl.module.hotel.dal.mysql.device.DeviceMapper;
import com.nexloko.lkl.module.hotel.service.userstore.UserStoreService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/** 无须数据库，验证候选查询的权限门槛、关键字门槛和字段投影。 */
@ExtendWith(MockitoExtension.class)
class StoreGatewayPositionManageServiceTest {

    @Mock private DeviceMapper deviceMapper;
    @Mock private UserStoreService userStoreService;
    @InjectMocks private StoreGatewayPositionManageService service;

    @Test
    void unauthorizedStoreMustNotReadCandidates() {
        when(userStoreService.hasStorePermission(99L)).thenReturn(false);
        assertThrows(IllegalArgumentException.class, () -> service.candidates(99L, "WIFI", "1234"));
        verifyNoInteractions(deviceMapper);
    }

    @Test
    void tooShortKeywordMustNotScanDeviceTable() {
        when(userStoreService.hasStorePermission(100L)).thenReturn(true);
        assertThrows(IllegalArgumentException.class, () -> service.candidates(100L, "WIFI", "123"));
        verifyNoInteractions(deviceMapper);
    }

    @Test
    void wifiCandidateReturnsOnlyMinimalFields() {
        when(userStoreService.hasStorePermission(100L)).thenReturn(true);
        DeviceDO device = new DeviceDO();
        device.setId(300L);
        device.setDeviceMac("789F3800000D");
        device.setDeviceName("大堂 WiFi 网关");
        device.setHardwareVersion("50");
        device.setOnlineStatus(1);
        when(deviceMapper.selectList(any(LambdaQueryWrapper.class)))
                .thenReturn(Collections.singletonList(device));

        List<StoreGatewayCandidateRespVO> rows = service.candidates(100L, "wifi", "000D");

        assertEquals(1, rows.size());
        assertEquals(300L, rows.get(0).getId());
        assertEquals("789F3800000D", rows.get(0).getDeviceMac());
        assertEquals("50", rows.get(0).getHardwareVersion());
        assertEquals(1, rows.get(0).getOnlineStatus());
        verify(deviceMapper, times(1)).selectList(any(LambdaQueryWrapper.class));
    }
}
