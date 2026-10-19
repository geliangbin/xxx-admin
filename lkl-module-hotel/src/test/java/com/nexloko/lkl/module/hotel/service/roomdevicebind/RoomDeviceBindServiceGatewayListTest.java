package com.nexloko.lkl.module.hotel.service.roomdevicebind;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.nexloko.lkl.module.hotel.controller.app.device.vo.GatewayStoreRespVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.device.DeviceDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.roomdevicebind.RoomDeviceBindDO;
import com.nexloko.lkl.module.hotel.dal.mysql.device.DeviceMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.roomdevicebind.RoomDeviceBindMapper;
import com.nexloko.lkl.module.hotel.enums.GatewaySubTypeEnum;
import com.nexloko.lkl.module.hotel.service.userstore.UserStoreService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class RoomDeviceBindServiceGatewayListTest {

    @Mock private RoomDeviceBindMapper bindMapper;
    @Mock private DeviceMapper deviceMapper;
    @Mock private UserStoreService userStoreService;
    @InjectMocks private RoomDeviceBindServiceImpl service;

    private RoomDeviceBindDO bind(Long id, Long deviceId, String mac, String position) {
        return RoomDeviceBindDO.builder().id(id).deviceId(deviceId).deviceMac(mac)
                .position(position).bindTime(LocalDateTime.of(2026, 10, 19, 15, 4, 9)).build();
    }

    private DeviceDO device(Long id, String hw, Integer online) {
        DeviceDO d = new DeviceDO();
        d.setId(id);
        d.setDeviceName("位置网关" + id);
        d.setHardwareVersion(hw);
        d.setOnlineStatus(online);
        return d;
    }

    @Test
    void wifiTypeShouldOnlyReturnMatchingGatewayWithDisplayFields() {
        when(userStoreService.hasStorePermission(100L)).thenReturn(true);
        when(bindMapper.selectActiveStoreGateways(100L)).thenReturn(Arrays.asList(
                bind(10L, 1L, "AAAABBBB0001", "大厅"), bind(11L, 2L, "AAAABBBB0002", "电梯口")));
        when(deviceMapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(Arrays.asList(
                device(1L, GatewaySubTypeEnum.WIFI.getHardwareVersions().get(0), 1),
                device(2L, GatewaySubTypeEnum.BLE.getHardwareVersions().get(0), 0)));

        List<GatewayStoreRespVO> data = service.getStoreGatewayList(100L, "wifi");

        assertEquals(1, data.size());
        GatewayStoreRespVO vo = data.get(0);
        assertEquals(10L, vo.getBindId());
        assertEquals("大厅", vo.getPosition());
        assertEquals("WIFI", vo.getSubType());
        assertEquals("WiFi网关", vo.getSubTypeName());
        assertEquals("在线", vo.getOnlineStatus());
        assertEquals("2026-10-19 15:04:09", vo.getBindTime());
        verify(deviceMapper, times(1)).selectList(any(LambdaQueryWrapper.class));
        verify(deviceMapper, never()).selectById(any());
    }

    @Test
    void bleTypeShouldIncludeOfflineGateway() {
        when(userStoreService.hasStorePermission(100L)).thenReturn(true);
        when(bindMapper.selectActiveStoreGateways(100L)).thenReturn(
                Collections.singletonList(bind(21L, 2L, "AAAABBBB0002", "二楼走廊")));
        when(deviceMapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(Collections.singletonList(
                device(2L, GatewaySubTypeEnum.BLE.getHardwareVersions().get(0), 0)));

        List<GatewayStoreRespVO> data = service.getStoreGatewayList(100L, " BLE ");

        assertEquals(1, data.size());
        assertEquals("BLE", data.get(0).getSubType());
        assertEquals("蓝牙网关", data.get(0).getSubTypeName());
        assertEquals("离线", data.get(0).getOnlineStatus());
    }

    @Test
    void noPositionBindsShouldReturnEmptyWithoutDeviceQuery() {
        when(userStoreService.hasStorePermission(100L)).thenReturn(true);
        when(bindMapper.selectActiveStoreGateways(100L)).thenReturn(Collections.emptyList());
        assertTrue(service.getStoreGatewayList(100L, "BLE").isEmpty());
        verifyNoInteractions(deviceMapper);
    }

    @Test
    void missingDeviceShouldNotReturnGhostBind() {
        when(userStoreService.hasStorePermission(100L)).thenReturn(true);
        when(bindMapper.selectActiveStoreGateways(100L)).thenReturn(
                Collections.singletonList(bind(31L, 3L, "AAAABBBB0003", "门口")));
        when(deviceMapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(Collections.emptyList());
        assertTrue(service.getStoreGatewayList(100L, "WIFI").isEmpty());
    }

    @Test
    void invalidTypeAndStoreIdShouldReject() {
        assertThrows(RuntimeException.class, () -> service.getStoreGatewayList(100L, "UNKNOWN"));
        assertThrows(RuntimeException.class, () -> service.getStoreGatewayList(null, "WIFI"));
        assertThrows(RuntimeException.class, () -> service.getStoreGatewayList(0L, "WIFI"));
        verifyNoInteractions(bindMapper);
    }

    @Test
    void unauthorizedStoreMustNotReadPositionBinds() {
        when(userStoreService.hasStorePermission(200L)).thenReturn(false);
        assertThrows(RuntimeException.class, () -> service.getStoreGatewayList(200L, "WIFI"));
        verifyNoInteractions(bindMapper, deviceMapper);
    }
}
