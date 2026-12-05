package com.nexloko.lkl.module.hotel.service.writecard;

import cn.hutool.json.JSONUtil;
import com.nexloko.lkl.framework.common.exception.ServiceException;
import com.nexloko.lkl.module.hotel.controller.admin.writecard.vo.GeneralCardReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.writecard.vo.GeneralCardWriteResultReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.writecard.vo.ProductionCardWriteResultReqVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.cardrecord.CardRecordDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.store.StoreDO;
import com.nexloko.lkl.module.hotel.dal.mysql.cardrecord.CardRecordMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.store.StoreMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Arrays;

import static com.nexloko.lkl.module.hotel.constant.CardRecordStatusConstants.*;
import static com.nexloko.lkl.module.hotel.enums.ErrorCodeConstants.CARD_RECORD_LOG_SECTOR_RESERVED;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class WriteCardServiceImplTest {

    private static final long STORE_ID = 4L;
    private static final long ROOM_ID = 12L;
    private static final long ORDER_ID = 90L;
    private static final String CARD_NUMBER = "000000000001";

    private final CardRecordMapper records = mock(CardRecordMapper.class);
    private final StoreMapper stores = mock(StoreMapper.class);
    private final WriteCardServiceImpl service = new WriteCardServiceImpl();

    @BeforeEach
    void injectStoresAndRecords() {
        ReflectionTestUtils.setField(service, "cardRecordMapper", records);
        ReflectionTestUtils.setField(service, "storeMapper", stores);
        when(stores.selectCardConfigForUpdate(STORE_ID)).thenReturn(new StoreDO());
    }

    @Test
    void lateRoomSuccessPreservesNewerEffectiveRecordAndRecordsWriteEvidence() {
        when(records.selectOne(any())).thenReturn(cardRecord(21L, PENDING_WRITE));
        when(records.selectCount(any())).thenReturn(1L);
        when(records.update(any(CardRecordDO.class), any())).thenReturn(1);

        assertTrue(service.confirmProductionCardWriteResult(roomResult(21L, true)));

        ArgumentCaptor<CardRecordDO> update = ArgumentCaptor.forClass(CardRecordDO.class);
        verify(records).update(update.capture(), any());
        assertEquals(REWRITTEN, update.getValue().getStatus());
        assertTrue(JSONUtil.parseObj(update.getValue().getCardContent()).getBool("writeSuccess"));
    }

    @Test
    void legacyRoomCallbackRejectsAmbiguousHistoryIncludingCompletedOlderAttempt() {
        when(records.selectList(any())).thenReturn(Arrays.asList(
                cardRecord(21L, EFFECTIVE), cardRecord(22L, PENDING_WRITE)));

        assertFalse(service.confirmProductionCardWriteResult(roomResult(null, false)));
        verify(records, never()).update(any(CardRecordDO.class), any());
    }

    @Test
    void delayedConflictingRoomResultCannotChangeSuccessfulAttempt() {
        when(records.selectOne(any())).thenReturn(cardRecord(21L, EFFECTIVE));

        assertFalse(service.confirmProductionCardWriteResult(roomResult(21L, false)));
        assertTrue(service.confirmProductionCardWriteResult(roomResult(21L, true)));
        verify(records, never()).update(any(CardRecordDO.class), any());
    }

    @Test
    void exactGeneralSuccessConfirmsAttemptBeforeSupersedingOlderRecord() {
        CardRecordDO record = cardRecord(22L, PENDING_WRITE);
        record.setCardType("楼层卡");
        when(records.selectById(22L)).thenReturn(record);
        when(records.selectCount(any())).thenReturn(0L);
        when(records.update(any(CardRecordDO.class), any())).thenReturn(1);

        GeneralCardWriteResultReqVO result = new GeneralCardWriteResultReqVO();
        result.setRecordId(22L);
        result.setStoreId(STORE_ID);
        result.setCardNumber(CARD_NUMBER);
        result.setSuccess(true);

        assertTrue(service.confirmGeneralCardWriteResult(result));

        ArgumentCaptor<CardRecordDO> updates = ArgumentCaptor.forClass(CardRecordDO.class);
        verify(records, times(2)).update(updates.capture(), any());
        assertEquals(EFFECTIVE, updates.getAllValues().get(0).getStatus());
        assertEquals(REWRITTEN, updates.getAllValues().get(1).getStatus());
    }

    @Test
    void generalIssuanceRejectsStoreSetToLogSectorBeforeInsertingRecord() {
        StoreDO store = new StoreDO();
        store.setCardSector(6);
        when(stores.selectById(STORE_ID)).thenReturn(store);
        GeneralCardReqVO request = new GeneralCardReqVO();
        request.setStoreId(STORE_ID);
        request.setCardType("全通卡");
        request.setCardNumber(CARD_NUMBER);
        request.setValidTimeStr("2099-01-01");
        request.setPermission("普通卡");

        ServiceException exception = assertThrows(ServiceException.class, () -> service.generalCard(request));

        assertEquals(CARD_RECORD_LOG_SECTOR_RESERVED.getCode(), exception.getCode());
        verifyNoInteractions(records);
    }

    private static CardRecordDO cardRecord(long recordId, int status) {
        return CardRecordDO.builder()
                .id(recordId)
                .storeId(STORE_ID)
                .roomId(ROOM_ID)
                .orderId(ORDER_ID)
                .cardNumber(CARD_NUMBER)
                .cardType("制作房卡")
                .type("写卡器发卡")
                .status(status)
                .build();
    }

    private static ProductionCardWriteResultReqVO roomResult(Long recordId, boolean success) {
        ProductionCardWriteResultReqVO result = new ProductionCardWriteResultReqVO();
        result.setRecordId(recordId);
        result.setStoreId(STORE_ID);
        result.setRoomId(ROOM_ID);
        result.setOrderId(ORDER_ID);
        result.setCardNumber(CARD_NUMBER);
        result.setSuccess(success);
        return result;
    }
}
