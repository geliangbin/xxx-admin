package com.nexloko.lkl.module.hotel.service.writecard.pc;

import cn.hutool.json.JSONObject;
import com.nexloko.lkl.framework.common.exception.ServiceException;
import com.nexloko.lkl.module.hotel.controller.admin.writecard.WriteCardController;
import com.nexloko.lkl.module.hotel.controller.admin.writecard.vo.ProductionCardReqVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.cardrecord.CardRecordDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.liveorder.LiveOrderDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.room.RoomDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.roomdevicebind.RoomDeviceBindDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.store.StoreDO;
import com.nexloko.lkl.module.hotel.dal.mysql.cardrecord.CardRecordMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.liveorder.LiveOrderMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.room.RoomMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.roomdevicebind.RoomDeviceBindMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.store.StoreMapper;
import com.nexloko.lkl.module.hotel.service.writecard.WriteCardService;
import com.nexloko.lkl.module.hotel.service.writecard.WriteCardServiceImpl;
import com.nexloko.lkl.module.hotel.util.LockUtil2;
import org.junit.jupiter.api.*;
import org.mockito.ArgumentCaptor;
import org.springframework.test.util.ReflectionTestUtils;
import java.time.LocalDateTime;
import java.util.function.Supplier;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class PcWriteCardEntryTest {
    WriteCardServiceImpl service;
    RoomMapper rooms;
    StoreMapper stores;
    CardRecordMapper records;
    RoomDeviceBindMapper binds;
    LiveOrderMapper orders;
    PcRoomCardIsolationService isolation;
    ProductionCardReqVO request;
    RoomDO room;
    StoreDO store;
    static final String MAC = "020000000063";

    @BeforeEach void setup() throws Exception {
        service = new WriteCardServiceImpl(); rooms = mock(RoomMapper.class);
        stores = mock(StoreMapper.class); records = mock(CardRecordMapper.class);
        binds = mock(RoomDeviceBindMapper.class); orders = mock(LiveOrderMapper.class);
        isolation = mock(PcRoomCardIsolationService.class);
        ReflectionTestUtils.setField(service, "roomMapper", rooms);
        ReflectionTestUtils.setField(service, "storeMapper", stores);
        ReflectionTestUtils.setField(service, "cardRecordMapper", records);
        ReflectionTestUtils.setField(service, "roomDeviceBindMapper", binds);
        ReflectionTestUtils.setField(service, "liveOrderMapper", orders);
        ReflectionTestUtils.setField(service, "pcRoomCardIsolationService", isolation);
        request = new ProductionCardReqVO(); request.setStoreId(1L); request.setRoomId(10L);
        request.setOrderId(20L); request.setCardNumber("00003983AEE0"); request.setCardType("制作房卡");
        request.setPermission("普通卡"); request.setBaseId("否"); request.setType("写卡器发卡");
        room = new RoomDO(); room.setId(10L); room.setStoreId(1L); room.setDeviceNumber("000003");
        store = new StoreDO(); store.setId(1L); store.setCode("000000000002"); store.setBaseIdCustomer("6AEB2B2B");
        store.setCardSector(5); store.setCardSectorPwd("FFFFFFFFFFFF");
        LiveOrderDO order = new LiveOrderDO(); order.setId(20L); order.setStoreId(1L); order.setRoomId(10L);
        order.setLiveOutAt(LocalDateTime.of(2099, 11, 17, 14, 0));
        RoomDeviceBindDO master = new RoomDeviceBindDO(); master.setDeviceMac(MAC);
        when(orders.selectByIdAndStoreId(20L, 1L)).thenReturn(order);
        when(rooms.selectByIdAndStoreIdCardForUpdate(10L, 1L)).thenReturn(room);
        when(rooms.updateRoomDeviceNumber(eq(10L), eq(1L), anyString())).thenReturn(1);
        when(stores.selectByIdAndStoreId(1L)).thenReturn(store);
        when(stores.updateBaseIdCustomer(eq(1L), anyString())).thenReturn(1);
        when(binds.selectMasterLockByRoomId(1L, 10L)).thenReturn(master);
        when(records.insert(any(CardRecordDO.class))).thenReturn(1);
        when(isolation.protect(any(), anyLong(), anyString(), anyString(), any())).thenAnswer(i -> i.getArgument(3));
    }
    String command(JSONObject result) {
        JSONObject sector = result.getJSONArray("data").getJSONObject(0);
        return sector.getJSONArray("data").getStr(0) + sector.getJSONArray("data").getStr(1).substring(0,8);
    }
    @Test void legacyEntryKeepsWireShapeAndDoesNotInvokePcGuard() {
        JSONObject result = service.productionCard(request);
        assertFalse(result.containsKey("roomCardContext"));
        assertEquals("000004", command(result).substring(2,8));
        assertEquals("04", command(result).substring(30,32));
        verifyNoInteractions(isolation);
        verify(binds, never()).selectActiveListByStoreId(anyLong());
    }
    @Test void legacyBaseIdStrategyIsNotChangedForOtherCallers() {
        request.setBaseId("6AEB2B2B");
        assertNotNull(service.productionCard(request));
        verify(stores).updateBaseIdCustomer(eq(1L), anyString());
        verifyNoInteractions(isolation);
    }
    @Test void pcEntryPersistsTheProtectedCommandAndReturnsBoundContext() throws Exception {
        JSONObject result = service.productionCardForPc(request);
        JSONObject context = result.getJSONObject("roomCardContext");
        assertEquals("1",context.getStr("storeId")); assertEquals("10",context.getStr("roomId"));
        assertEquals("20",context.getStr("orderId")); assertEquals(MAC,context.getStr("targetMac"));
        assertEquals(command(result), context.getStr("command"));
        verify(isolation).protect(eq(store), eq(10L), eq(MAC), eq(command(result)), any());
        ArgumentCaptor<CardRecordDO> saved = ArgumentCaptor.forClass(CardRecordDO.class);
        verify(records).insert(saved.capture()); assertEquals(command(result), saved.getValue().getCmd());
        assertEquals(5, saved.getValue().getStatus());
    }
    @Test void pcCollisionRetryAdvancesTheRealRoomAllocator() throws Exception {
        when(isolation.protect(any(),anyLong(),anyString(),anyString(),any())).thenAnswer(i -> {
            Supplier<String> next = i.getArgument(4);
            assertEquals("000005",next.get()); assertEquals("000006",next.get());
            String original = i.getArgument(3); String prefix = "A4000006" + original.substring(8,32);
            String pwd = LockUtil2.secret(prefix + MAC + store.getCode());
            return prefix + pwd + String.format("%02X",LockUtil2.calcCrc1("A4",prefix.substring(2)+pwd)&255);
        });
        JSONObject result = service.productionCardForPc(request);
        assertEquals("000006",command(result).substring(2,8));
        verify(rooms).updateRoomDeviceNumber(10L,1L,"000004");
        verify(rooms).updateRoomDeviceNumber(10L,1L,"000005");
        verify(rooms).updateRoomDeviceNumber(10L,1L,"000006");
        ArgumentCaptor<CardRecordDO> saved = ArgumentCaptor.forClass(CardRecordDO.class);
        verify(records).insert(saved.capture()); assertEquals(command(result),saved.getValue().getCmd());
    }
    @Test void invalidPcPolicyIsRejectedBeforeAnyDbWrite() {
        request.setBaseId("6AEB2B2B");
        assertThrows(ServiceException.class, () -> service.productionCardForPc(request));
        request.setBaseId("否"); request.setCardType("通卡");
        assertThrows(ServiceException.class, () -> service.productionCardForPc(request));
        request.setCardType("制作房卡"); request.setPermission("全通普通权限");
        assertThrows(ServiceException.class, () -> service.productionCardForPc(request));
        verifyNoInteractions(rooms, stores, records, binds, orders, isolation);
    }
    @Test void rejectedPcScopeNeverSavesAnIssuanceRecord() throws Exception {
        when(isolation.protect(any(),anyLong(),anyString(),anyString(),any()))
                .thenThrow(PcRoomCardPolicy.invalid("跨房MAC异常"));
        assertThrows(ServiceException.class, () -> service.productionCardForPc(request));
        verify(records, never()).insert(any(CardRecordDO.class));
    }
    @Test void httpRoutesRemainSeparate() {
        WriteCardController controller = new WriteCardController(); WriteCardService svc = mock(WriteCardService.class);
        ReflectionTestUtils.setField(controller,"writeCardService",svc);
        controller.productionCard(request); verify(svc).productionCard(request); verify(svc,never()).productionCardForPc(any());
        clearInvocations(svc);
        controller.productionPcCard(request); verify(svc).productionCardForPc(request); verify(svc,never()).productionCard(any());
    }
}
