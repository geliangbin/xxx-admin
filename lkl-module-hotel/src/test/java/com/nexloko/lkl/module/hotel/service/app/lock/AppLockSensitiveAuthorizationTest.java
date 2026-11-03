package com.nexloko.lkl.module.hotel.service.app.lock;

import com.nexloko.lkl.framework.common.exception.ServiceException;
import com.nexloko.lkl.module.hotel.controller.app.lock.vo.LockBleReqVO;
import com.nexloko.lkl.module.hotel.controller.app.lock.vo.LockBroadcastReqVO;
import com.nexloko.lkl.module.hotel.dal.mysql.device.DeviceMapper;
import com.nexloko.lkl.module.hotel.service.log.LogService;
import com.nexloko.lkl.module.hotel.dal.dataobject.room.RoomDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.roomdevicebind.RoomDeviceBindDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.store.StoreDO;
import com.nexloko.lkl.module.hotel.dal.mysql.room.RoomMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.roomdevicebind.RoomDeviceBindMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.store.StoreMapper;
import com.nexloko.lkl.module.hotel.service.userstore.UserStoreService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AppLockSensitiveAuthorizationTest {
    @Mock private UserStoreService userStoreService;
    @Mock private DeviceMapper deviceMapper;
    @Mock private LogService logService;
    @Mock private RoomMapper roomMapper;
    @Mock private StoreMapper storeMapper;
    @Mock private RoomDeviceBindMapper roomDeviceBindMapper;
    @InjectMocks private AppLockServiceImpl service;

    @Test void bleSecretsRequireActualRoomStorePermission() {
        RoomDO room = new RoomDO(); room.setId(7L); room.setStoreId(99L);
        when(roomMapper.selectById(7L)).thenReturn(room);
        assertThrows(ServiceException.class, () -> service.getBleData(new LockBleReqVO(7L, 99L)));
        verifyNoInteractions(storeMapper);
    }
    @Test void authorizedStoreCannotBeCombinedWithForeignRoom() {
        RoomDO room = new RoomDO(); room.setId(7L); room.setStoreId(99L);
        when(roomMapper.selectById(7L)).thenReturn(room);
        assertThrows(ServiceException.class, () -> service.getBleData(new LockBleReqVO(7L, 47L)));
        verifyNoInteractions(storeMapper);
    }
    @Test void commandCannotUseForeignStoreOrAnonymousActor() {
        assertThrows(ServiceException.class, () -> service.getLockCommand("A4", "AABBCCDDEEFF", 99L,
                "000000000063", null, null, null, null, null, null, 20));
        verifyNoInteractions(storeMapper, roomDeviceBindMapper);
    }
    @Test void allowedStoreCannotBeCombinedWithForeignDevice() {
        when(userStoreService.hasStorePermission(47L)).thenReturn(true);
        StoreDO store = new StoreDO(); store.setId(47L); store.setCode("00000000002F");
        when(storeMapper.selectById(47L)).thenReturn(store);
        RoomDeviceBindDO bind = new RoomDeviceBindDO(); bind.setStoreId(99L);
        when(roomDeviceBindMapper.selectActiveByDeviceMac("AABBCCDDEEFF")).thenReturn(bind);
        assertThrows(ServiceException.class, () -> service.getLockCommand("A4", "AABBCCDDEEFF", 47L,
                "00000000002F", null, null, null, null, null, null, 20));
    }
    @Test void authorizedMatchingRoomCanStillReadBleConfiguration() {
        RoomDO room = new RoomDO(); room.setId(7L); room.setStoreId(47L);
        StoreDO store = new StoreDO(); store.setId(47L); store.setCardSectorPwd("ABCDEF012345");
        when(roomMapper.selectById(7L)).thenReturn(room);
        when(userStoreService.hasStorePermission(47L)).thenReturn(true);
        when(storeMapper.selectById(47L)).thenReturn(store);
        assertEquals("ABCDEF012345", service.getBleData(new LockBleReqVO(7L,47L)).getCardSectorPwd());
    }
    @Test void unboundLockCannotReceiveSectorPasswordConfiguration() {
        when(userStoreService.hasStorePermission(47L)).thenReturn(true);
        StoreDO store = new StoreDO(); store.setId(47L); store.setCode("00000000002F");
        when(storeMapper.selectById(47L)).thenReturn(store);
        assertThrows(ServiceException.class, () -> service.getLockCommand("A2", "AABBCCDDEEFF", 47L,
                "00000000002F", null, null, "02", null, null, null, 20));
    }
    @Test void foreignRoomReplyCannotWritePowerOrLogs() {
        RoomDO room=new RoomDO(); room.setId(7L); room.setStoreId(99L);
        when(roomMapper.selectById(7L)).thenReturn(room);
        assertThrows(ServiceException.class, () -> service.reportLockReply(7L,99L,null,"AABBCCDDEEFF",null,"B0"));
        verifyNoInteractions(deviceMapper,storeMapper,logService);
    }
    @Test void ownRoomReplyCannotClaimAnotherStoresMac() {
        RoomDO room=new RoomDO(); room.setId(7L); room.setStoreId(47L);
        when(roomMapper.selectById(7L)).thenReturn(room);
        lenient().when(userStoreService.hasStorePermission(47L)).thenReturn(true);
        RoomDeviceBindDO bind=new RoomDeviceBindDO(); bind.setStoreId(99L); bind.setRoomId(9L);
        lenient().when(roomDeviceBindMapper.selectActiveByDeviceMac("AABBCCDDEEFF")).thenReturn(bind);
        assertThrows(ServiceException.class, () -> service.reportLockReply(7L,47L,null,"AABBCCDDEEFF",null,"B0"));
        verifyNoInteractions(deviceMapper,storeMapper,logService);
    }
    @Test void broadcastCannotWriteForeignMacUsingAllowedStoreId() {
        LockBroadcastReqVO req=broadcast();
        RoomDeviceBindDO bind=new RoomDeviceBindDO(); bind.setStoreId(99L); bind.setRoomId(9L);
        when(roomDeviceBindMapper.selectActiveByDeviceMac("AABBCCDDEEFF")).thenReturn(bind);
        assertThrows(ServiceException.class, () -> service.reportLockBroadcast(req,null));
        verifyNoInteractions(deviceMapper,storeMapper,logService);
        verify(roomMapper,never()).updateRoomPowerByStoreIdAndDeviceId(anyLong(),anyString(),anyString());
    }
    @Test void broadcastCannotPairAllowedRoomWithDifferentBindingRoom() {
        LockBroadcastReqVO req=broadcast(); req.setRoomId(7L);
        RoomDO room=new RoomDO(); room.setId(7L); room.setStoreId(47L);
        lenient().when(roomMapper.selectById(7L)).thenReturn(room);
        lenient().when(userStoreService.hasStorePermission(47L)).thenReturn(true);
        RoomDeviceBindDO bind=new RoomDeviceBindDO(); bind.setStoreId(47L); bind.setRoomId(9L);
        lenient().when(roomDeviceBindMapper.selectActiveByDeviceMac("AABBCCDDEEFF")).thenReturn(bind);
        assertThrows(ServiceException.class, () -> service.reportLockBroadcast(req,null));
        verifyNoInteractions(deviceMapper,storeMapper,logService);
    }
    @Test void authorizedBoundBroadcastStillUpdatesItsDeviceAndRoom() {
        com.baomidou.mybatisplus.core.metadata.TableInfoHelper.initTableInfo(
                new org.apache.ibatis.builder.MapperBuilderAssistant(new com.baomidou.mybatisplus.core.MybatisConfiguration(),""),
                com.nexloko.lkl.module.hotel.dal.dataobject.device.DeviceDO.class);
        LockBroadcastReqVO req=broadcast(); req.setRoomId(7L);
        when(userStoreService.hasStorePermission(47L)).thenReturn(true);
        RoomDO room=new RoomDO(); room.setId(7L); room.setStoreId(47L);
        when(roomMapper.selectById(7L)).thenReturn(room);
        RoomDeviceBindDO bind=new RoomDeviceBindDO(); bind.setStoreId(47L); bind.setRoomId(7L);
        when(roomDeviceBindMapper.selectActiveByDeviceMac("AABBCCDDEEFF")).thenReturn(bind);
        assertTrue(service.reportLockBroadcast(req,null).getSuccess());
        verify(roomMapper).updateRoomPowerByStoreIdAndDeviceId(47L,"86","AABBCCDDEEFF");
        verify(deviceMapper).update(isNull(),any(com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper.class));
    }
    private LockBroadcastReqVO broadcast() {
        LockBroadcastReqVO req=new LockBroadcastReqVO(); req.setStoreId(47L);
        req.setDeviceMac("AABBCCDDEEFF"); req.setPower(86); return req;
    }
    @Test void allowedStoreCannotSupplyAnotherStoreProtocolCode() {
        when(userStoreService.hasStorePermission(47L)).thenReturn(true);
        StoreDO store = new StoreDO(); store.setId(47L); store.setCode("00000000002F");
        when(storeMapper.selectById(47L)).thenReturn(store);
        assertThrows(ServiceException.class, () -> service.getLockCommand("PWD", "AABBCCDDEEFF", 47L,
                "000000000063", null, null, null, null, null, null, 20));
    }
}
