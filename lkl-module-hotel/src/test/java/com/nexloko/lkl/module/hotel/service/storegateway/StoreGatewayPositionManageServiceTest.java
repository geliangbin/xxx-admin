package com.nexloko.lkl.module.hotel.service.storegateway;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.nexloko.lkl.module.hotel.controller.admin.storegateway.vo.StoreGatewayCandidateRespVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.device.DeviceDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.room.RoomDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.roomdevicebind.RoomDeviceBindDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.store.StoreDO;
import com.nexloko.lkl.module.hotel.dal.mysql.device.DeviceMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.room.RoomMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.roomdevicebind.RoomDeviceBindMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.store.StoreMapper;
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

/** PC 固定位置绑定：候选搜索包括已占用设备，但绝不允许二次绑定/跨门店位置泄露。 */
@ExtendWith(MockitoExtension.class)
class StoreGatewayPositionManageServiceTest {
    @Mock private DeviceMapper deviceMapper;
    @Mock private RoomDeviceBindMapper bindMapper;
    @Mock private RoomMapper roomMapper;
    @Mock private StoreMapper storeMapper;
    @Mock private UserStoreService userStoreService;
    @InjectMocks private StoreGatewayPositionManageService service;

    private static DeviceDO device(String hardware) {
        DeviceDO d = new DeviceDO();
        d.setId(300L);
        d.setDeviceMac("789F3800000D");
        d.setDeviceName("大堂网关");
        d.setProductName("NexLoko WiFi 网关");
        d.setDeviceSn("SN-000D");
        d.setHardwareVersion(hardware);
        d.setOnlineStatus(1);
        return d;
    }

    @Test
    void unauthorizedStoreMustNotReadCandidates() {
        when(userStoreService.hasStorePermission(99L)).thenReturn(false);
        assertThrows(IllegalArgumentException.class, () -> service.candidates(99L, null, "000D"));
        verifyNoInteractions(deviceMapper, bindMapper);
    }

    @Test
    void tooShortKeywordMustNotScanDeviceTable() {
        when(userStoreService.hasStorePermission(100L)).thenReturn(true);
        assertThrows(IllegalArgumentException.class, () -> service.candidates(100L, null, "123"));
        verifyNoInteractions(deviceMapper, bindMapper);
    }

    @Test
    void defaultSearchFindsAvailableWifiWithoutChoosingType() {
        when(userStoreService.hasStorePermission(100L)).thenReturn(true);
        when(deviceMapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(Collections.singletonList(device("50")));
        when(bindMapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(Collections.emptyList());

        List<StoreGatewayCandidateRespVO> rows = service.candidates(100L, null, "000D");
        assertEquals(1, rows.size());
        assertEquals("WIFI", rows.get(0).getSubType());
        assertEquals("NexLoko WiFi 网关", rows.get(0).getProductName());
        assertEquals("AVAILABLE", rows.get(0).getBindStatus());
        assertTrue(rows.get(0).getBindable());
        verify(bindMapper).selectList(any(LambdaQueryWrapper.class));
    }

    @Test
    void boundToAnotherPositionStillVisibleButNotBindable() {
        when(userStoreService.hasStorePermission(100L)).thenReturn(true);
        when(deviceMapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(Collections.singletonList(device("50")));
        when(bindMapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(Collections.singletonList(
                RoomDeviceBindDO.builder().id(2L).deviceId(300L).deviceMac("789F3800000D")
                        .storeId(100L).roomId(0L).position("一楼大堂").build()));
        StoreDO store = new StoreDO(); store.setId(100L); store.setName("体验店");
        when(storeMapper.selectBatchIds(any())).thenReturn(Collections.singletonList(store));

        StoreGatewayCandidateRespVO row = service.candidates(100L, "WIFI", "000D").get(0);
        assertFalse(row.getBindable());
        assertEquals("POSITION", row.getBindStatus());
        assertTrue(row.getBindingDescription().contains("一楼大堂"));
    }

    @Test
    void boundToRoomShowsRoomNumber() {
        when(userStoreService.hasStorePermission(100L)).thenReturn(true);
        when(deviceMapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(Collections.singletonList(device("51")));
        when(bindMapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(Collections.singletonList(
                RoomDeviceBindDO.builder().id(3L).deviceId(300L).deviceMac("789F3800000D")
                        .storeId(100L).roomId(900L).build()));
        StoreDO store = new StoreDO(); store.setId(100L); store.setName("体验店");
        RoomDO room = new RoomDO(); room.setId(900L); room.setNum("706");
        when(storeMapper.selectBatchIds(any())).thenReturn(Collections.singletonList(store));
        when(roomMapper.selectBatchIds(any())).thenReturn(Collections.singletonList(room));

        StoreGatewayCandidateRespVO row = service.candidates(100L, null, "000D").get(0);
        assertEquals("BLE", row.getSubType());
        assertFalse(row.getBindable());
        assertEquals("ROOM", row.getBindStatus());
        assertTrue(row.getBindingDescription().contains("706"));
    }

    @Test
    void otherStoreOccupancyMustNotLeakLocation() {
        when(userStoreService.hasStorePermission(100L)).thenReturn(true);
        when(userStoreService.hasStorePermission(999L)).thenReturn(false);
        when(deviceMapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(Collections.singletonList(device("50")));
        when(bindMapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(Collections.singletonList(
                RoomDeviceBindDO.builder().id(4L).deviceId(300L).deviceMac("789F3800000D")
                        .storeId(999L).roomId(777L).position("秘密位置").build()));

        StoreGatewayCandidateRespVO row = service.candidates(100L, null, "000D").get(0);
        assertFalse(row.getBindable());
        assertEquals("ROOM", row.getBindStatus());
        assertFalse(row.getBindingDescription().contains("999"));
        assertFalse(row.getBindingDescription().contains("777"));
        assertFalse(row.getBindingDescription().contains("秘密位置"));
        verifyNoInteractions(storeMapper, roomMapper);
    }

    @Test
    void legacyUniqueSlotMustBlockEvenAnUnboundGateway() {
        when(userStoreService.hasStorePermission(100L)).thenReturn(true);
        when(deviceMapper.selectList(any(LambdaQueryWrapper.class)))
                .thenReturn(Collections.singletonList(device("50")));
        when(bindMapper.selectList(any(LambdaQueryWrapper.class)))
                .thenReturn(Collections.emptyList());
        when(bindMapper.countLegacyPositionSlotIndex()).thenReturn(1);
        when(bindMapper.countLegacyPositionSlotOccupancy()).thenReturn(1);

        StoreGatewayCandidateRespVO row = service.candidates(100L, null, "000D").get(0);
        assertFalse(row.getBindable());
        assertEquals("INDEX_BLOCKED", row.getBindStatus());
        assertTrue(row.getBindHint().contains("索引升级"));
    }

    @Test
    void migratedUniqueSlotAllowsAnotherUnboundGateway() {
        when(userStoreService.hasStorePermission(100L)).thenReturn(true);
        when(deviceMapper.selectList(any(LambdaQueryWrapper.class)))
                .thenReturn(Collections.singletonList(device("50")));
        when(bindMapper.selectList(any(LambdaQueryWrapper.class)))
                .thenReturn(Collections.emptyList());
        when(bindMapper.countLegacyPositionSlotIndex()).thenReturn(0);

        StoreGatewayCandidateRespVO row = service.candidates(100L, null, "000D").get(0);
        assertTrue(row.getBindable());
        assertEquals("AVAILABLE", row.getBindStatus());
        verify(bindMapper, never()).countLegacyPositionSlotOccupancy();
    }

    @Test
    void unsupportedHardwareVersionIsVisibleButNotBindable() {
        when(userStoreService.hasStorePermission(100L)).thenReturn(true);
        when(deviceMapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(Collections.singletonList(device("99")));
        when(bindMapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(Collections.emptyList());
        StoreGatewayCandidateRespVO row = service.candidates(100L, null, "000D").get(0);
        assertEquals("UNKNOWN", row.getSubType());
        assertEquals("INVALID", row.getBindStatus());
        assertFalse(row.getBindable());
    }
}
