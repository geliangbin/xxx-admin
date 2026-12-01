package com.nexloko.lkl.module.hotel.service.writecard;

import com.nexloko.lkl.framework.common.exception.ServiceException;
import com.nexloko.lkl.module.hotel.controller.admin.writecard.vo.CardAnalysisReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.writecard.vo.CardAnalysisRespVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.cardrecord.CardRecordDO;
import com.nexloko.lkl.module.hotel.dal.mysql.cardrecord.CardRecordMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.room.RoomMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDateTime;

import static com.nexloko.lkl.module.hotel.constant.CardRecordStatusConstants.FAILED;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class UidOnlyCardAnalysisTest {

    private static final long STORE_ID = 22L;
    private static final String UID = "00FF00FF00FF";

    private final WriteCardServiceImpl service = new WriteCardServiceImpl();
    private final CardRecordMapper records = mock(CardRecordMapper.class);
    private final RoomMapper rooms = mock(RoomMapper.class);
    private final CardAnalysisReqVO request = new CardAnalysisReqVO();

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(service, "cardRecordMapper", records);
        ReflectionTestUtils.setField(service, "roomMapper", rooms);
        request.setCardNumber(" 00ff00ff00ff ");
        request.setStoreId(STORE_ID);
    }

    @Test
    void returnsLatestFailedAttemptWithoutInferringPhysicalCardContents() {
        CardRecordDO record = CardRecordDO.builder()
                .storeId(STORE_ID)
                .cardType("通卡")
                .status(FAILED)
                .permission("普通卡")
                .validTime(LocalDateTime.of(2030, 10, 15, 23, 59, 59))
                .build();
        when(records.selectLatestByCardNumberAndStoreId(UID, STORE_ID)).thenReturn(record);

        CardAnalysisRespVO result = service.analysisCard(request);

        assertEquals("ISSUANCE_RECORD", result.getAnalysisSource());
        assertTrue(result.getRecordFound());
        assertEquals(FAILED, result.getStatus());
        assertEquals("2030-10-15 23:59:59", result.getCardUtcTime());
        assertEquals("所有楼层权限", result.getCardFloor());
        assertEquals("普通卡", result.getPermission());
        assertNull(result.getCardType1());
        assertNull(result.getCardMac());
        assertNull(result.getUtcTime());
        assertNull(result.getCreator());
        verifyNoInteractions(rooms);
    }

    @Test
    void returnsUidWhenStoreHasNoIssuanceRecord() {
        CardAnalysisRespVO result = service.analysisCard(request);

        assertFalse(result.getRecordFound());
        assertEquals(UID, result.getCardNumber());
        assertNull(result.getStatus());
        verify(records).selectLatestByCardNumberAndStoreId(UID, STORE_ID);
        verifyNoInteractions(rooms);
    }

    @Test
    void rejectsRecordFromDifferentStore() {
        CardRecordDO record = CardRecordDO.builder().storeId(21L).build();
        when(records.selectLatestByCardNumberAndStoreId(UID, STORE_ID)).thenReturn(record);

        assertThrows(ServiceException.class, () -> service.analysisCard(request));
        verifyNoInteractions(rooms);
    }

    @Test
    void incompletePayloadReturnsCodedWarningSoTheAnalysisDialogCanOpen() {
        request.setCmd1("");
        assertNotNull(service.analysisCard(request).getAnalysisWarningCode());

        request.setCmd1(null);
        request.setCmd("0011");
        assertNotNull(service.analysisCard(request).getAnalysisWarningCode());
        verifyNoInteractions(rooms);
    }

    @Test
    void rejectsMalformedOrPlaceholderUidBeforeDatabaseQuery() {
        for (String uid : new String[] {"123", "000000000000", "FFFFFFFFFFFF", "BAD-00000000"}) {
            request.setCardNumber(uid);
            assertThrows(ServiceException.class, () -> service.analysisCard(request));
        }
        verifyNoInteractions(records);
    }
}
