package com.nexloko.lkl.module.hotel.service.app.card;

import com.nexloko.lkl.framework.common.exception.ServiceException;
import com.nexloko.lkl.module.hotel.controller.app.card.vo.RoomExtension;
import com.nexloko.lkl.module.hotel.dal.dataobject.cardrecord.CardRecordDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.liveorder.LiveOrderDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.room.RoomDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.roomextension.RoomExtensionDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.store.StoreDO;
import com.nexloko.lkl.module.hotel.dal.mysql.cardrecord.CardRecordMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.liveorder.LiveOrderMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.room.RoomMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.roomextension.RoomExtensionMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.store.StoreMapper;
import com.nexloko.lkl.module.hotel.service.store.StoreService;
import com.nexloko.lkl.module.hotel.service.userstore.UserStoreService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.function.Executable;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import java.time.LocalDateTime;
import static com.nexloko.lkl.module.hotel.enums.ErrorCodeConstants.SELF_IOT_STORE_FORBIDDEN;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CardServiceAuthorizationTest {
    @Mock private UserStoreService userStoreService;
    @Mock private CardRecordMapper cardRecordMapper;
    @Mock private StoreMapper storeMapper;
    @Mock private StoreService storeService;
    @Mock private LiveOrderMapper liveOrderMapper;
    @Mock private RoomMapper roomMapper;
    @Mock private RoomExtensionMapper roomExtensionMapper;
    @InjectMocks private CardServiceImpl service;

    @Test void baseIdRotationCannotWriteForeignStore() {
        forbidden(() -> service.updateBaseId(99L,"floor"));
        verifyNoInteractions(storeMapper);
    }
    @Test void nfcCardRejectsForeignStoreBeforeRawPrequeries() {
        RoomExtension req=new RoomExtension(); req.setStoreId(99L);
        forbidden(() -> service.buildCard(req));
        verifyNoInteractions(storeMapper,storeService,liveOrderMapper,roomExtensionMapper,cardRecordMapper);
    }
    @Test void nfcCallbackCannotInsertOrInvalidateForeignStoreCards() {
        CardRecordDO req=callback(); req.setStoreId(99L);
        forbidden(() -> service.cardCallBack(req));
        verifyNoInteractions(cardRecordMapper,liveOrderMapper,roomMapper,roomExtensionMapper);
    }
    @Test void authorizedStoreCannotSubmitAnotherStoresOrder() {
        lenient().when(userStoreService.hasStorePermission(47L)).thenReturn(true);
        CardRecordDO req=callback(); req.setOrderId(7L); req.setRoomId(8L);
        LiveOrderDO order=new LiveOrderDO(); order.setId(7L); order.setStoreId(99L); order.setRoomId(8L);
        lenient().when(liveOrderMapper.selectById(7L)).thenReturn(order);
        forbidden(() -> service.cardCallBack(req));
        verifyNoInteractions(cardRecordMapper,roomExtensionMapper);
    }
    @Test void authorizedStoreCannotSubmitAnotherStoresRoom() {
        lenient().when(userStoreService.hasStorePermission(47L)).thenReturn(true);
        CardRecordDO req=callback(); req.setOrderId(7L); req.setRoomId(8L);
        LiveOrderDO order=new LiveOrderDO(); order.setId(7L); order.setStoreId(47L); order.setRoomId(8L);
        RoomDO room=new RoomDO(); room.setId(8L); room.setStoreId(99L);
        lenient().when(liveOrderMapper.selectById(7L)).thenReturn(order);
        lenient().when(roomMapper.selectById(8L)).thenReturn(room);
        forbidden(() -> service.cardCallBack(req));
        verifyNoInteractions(cardRecordMapper,roomExtensionMapper);
    }
    @Test void allowedOrderAndRoomMustAlsoReferToEachOther() {
        lenient().when(userStoreService.hasStorePermission(47L)).thenReturn(true);
        CardRecordDO req=callback(); req.setOrderId(7L); req.setRoomId(8L);
        LiveOrderDO order=new LiveOrderDO(); order.setId(7L); order.setStoreId(47L); order.setRoomId(9L);
        lenient().when(liveOrderMapper.selectById(7L)).thenReturn(order);
        forbidden(() -> service.cardCallBack(req));
        verifyNoInteractions(cardRecordMapper,roomExtensionMapper);
    }
    @Test void extensionIdCannotCompleteAnotherStoresRequest() {
        lenient().when(userStoreService.hasStorePermission(47L)).thenReturn(true);
        CardRecordDO req=callback(); req.setExtensionId(77L);
        RoomExtensionDO extension=new RoomExtensionDO(); extension.setId(77L); extension.setStoreId(99L);
        lenient().when(roomExtensionMapper.selectById(77L)).thenReturn(extension);
        forbidden(() -> service.cardCallBack(req));
        verifyNoInteractions(cardRecordMapper);
    }
    @Test void authorizedBaseIdRotationStillWorks() {
        when(userStoreService.hasStorePermission(47L)).thenReturn(true);
        StoreDO store=new StoreDO(); store.setId(47L);
        when(storeMapper.selectById(47L)).thenReturn(store);
        assertTrue(service.updateBaseId(47L,"floor").matches("[0-9A-Fa-f]{8}"));
        verify(storeMapper).updateBaseIdFloor(eq(47L),anyString());
    }
    @Test void authorizedRoomCardCallbackStillInsertsMatchingStoreAndOrder() {
        when(userStoreService.hasStorePermission(47L)).thenReturn(true);
        CardRecordDO req=callback(); req.setOrderId(7L); req.setRoomId(8L);
        LiveOrderDO order=new LiveOrderDO(); order.setId(7L); order.setStoreId(47L); order.setRoomId(8L);
        RoomDO room=new RoomDO(); room.setId(8L); room.setStoreId(47L);
        when(liveOrderMapper.selectById(7L)).thenReturn(order);
        when(roomMapper.selectById(8L)).thenReturn(room);
        assertTrue(service.cardCallBack(req));
        verify(cardRecordMapper).insert(argThat((CardRecordDO record) -> record.getStoreId().equals(47L)
                && record.getOrderId().equals(7L) && record.getRoomId().equals(8L)));
    }
    private CardRecordDO callback() {
        CardRecordDO req=new CardRecordDO(); req.setStoreId(47L); req.setCardNumber("000000000001");
        req.setCmd("A400"); req.setValidTime(LocalDateTime.now().plusDays(1)); return req;
    }
    private void forbidden(Executable action) {
        assertEquals(SELF_IOT_STORE_FORBIDDEN.getCode(),assertThrows(ServiceException.class,action).getCode());
    }
}
