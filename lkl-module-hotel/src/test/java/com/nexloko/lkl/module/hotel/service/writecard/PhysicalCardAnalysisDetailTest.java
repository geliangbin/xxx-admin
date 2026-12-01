package com.nexloko.lkl.module.hotel.service.writecard;

import com.nexloko.lkl.framework.common.exception.ServiceException;
import com.nexloko.lkl.module.hotel.controller.admin.writecard.vo.CardAnalysisReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.writecard.vo.CardAnalysisRespVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.cardrecord.CardRecordDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.room.RoomDO;
import com.nexloko.lkl.module.hotel.dal.mysql.cardrecord.CardRecordMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.room.RoomMapper;
import com.nexloko.lkl.module.hotel.service.writecard.dto.RoomAnalysisContextDTO;
import com.nexloko.lkl.module.hotel.util.CardExpiryTime;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDateTime;

import static com.nexloko.lkl.module.hotel.enums.ErrorCodeConstants.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class PhysicalCardAnalysisDetailTest {
    private static final long STORE = 22L;
    private static final String UID = "001122334455";
    private static final String MAC = "020000000123";
    private static final String CARD_BASE = "11223344";
    private static final LocalDateTime EXPIRY = LocalDateTime.of(2099, 10, 15, 23, 59, 59);
    private static final LocalDateTime SWIPE = LocalDateTime.of(2026, 11, 30, 19, 49, 15);

    private final WriteCardServiceImpl service = new WriteCardServiceImpl();
    private final CardRecordMapper records = mock(CardRecordMapper.class);
    private final RoomMapper rooms = mock(RoomMapper.class);
    private final CardAnalysisReqVO request = new CardAnalysisReqVO();
    private final CardRecordDO record = CardRecordDO.builder().id(7L).storeId(STORE)
            .cardNumber(UID).cardType("通卡").status(1).validTime(EXPIRY).build();

    @BeforeEach
    void prepare() {
        ReflectionTestUtils.setField(service, "cardRecordMapper", records);
        ReflectionTestUtils.setField(service, "roomMapper", rooms);
        record.setCreator("frontdesk");
        when(records.selectLatestByCardNumberAndStoreId(UID, STORE)).thenReturn(record);
        request.setStoreId(STORE);
        request.setCardNumber(UID);
        request.setCmd1("A4000000" + CardExpiryTime.toHex(EXPIRY) + "000000" + CARD_BASE + "0A" + "FF".repeat(32));
    }

    private String swipe(String result, String lockBase) {
        return CardExpiryTime.toHex(SWIPE) + "39" + result + "14" + lockBase + "0000"
                + "00000000" + "05" + MAC + "C3" + "FF".repeat(23);
    }

    @Test
    void showsCardAndLastSwipeAsSeparateSections() {
        request.setCmd(swipe("01", CARD_BASE));
        RoomDO bound = RoomDO.builder().id(8L).storeId(STORE).num("803").build();
        RoomAnalysisContextDTO binding = new RoomAnalysisContextDTO();
        binding.setBuildName("1栋");
        binding.setFloorNumber("8");
        when(rooms.selectByStoreIdAndDeviceId(STORE, MAC)).thenReturn(bound);
        when(rooms.selectRoomAnalysisContext(8L, STORE)).thenReturn(binding);

        CardAnalysisRespVO result = service.analysisCard(request);

        assertEquals("通卡", result.getCardType());
        assertEquals("0A", result.getFunctionMode());
        assertEquals("/", result.getRoomNo());
        assertNull(result.getCardBuild());
        assertNull(result.getCardFloor());
        assertEquals("frontdesk", result.getCreator());
        assertEquals("2099-10-15 23:59:59", result.getCardUtcTime());
        assertEquals(1, result.getStatus());
        assertEquals("2026-11-30 19:49:15", result.getUtcTime());
        assertEquals(MAC, result.getCardMac());
        assertEquals("803", result.getLockRoomNo());
        assertEquals("1栋", result.getBuild());
        assertEquals("8", result.getFloor());
        assertEquals("57", result.getPower());
        assertEquals("反锁关闭", result.getLockStatus());
        assertEquals("05", result.getCardSector());
        assertEquals("楼栋卡", result.getCardType1());
        assertEquals("执行成功", result.getExecuteResult());
        assertEquals(CARD_BASE, result.getBaseId());
        assertEquals(CARD_BASE, result.getCardBaseId());
        assertFalse(result.getBaseIdMismatch());
        verify(rooms).updateRoomPowerByStoreIdAndDeviceId(STORE, "57", MAC);
    }

    @Test
    void displaysAllAreasForExplicitFullAccessRecord() {
        record.setCardType("全通卡");
        CardAnalysisRespVO result = service.analysisCard(request);
        assertEquals("所有楼层权限", result.getCardFloor());
        assertEquals("所有楼栋权限", result.getCardBuild());
    }

    @Test
    void preservesHistoricalRejectionAlongsideEffectivePhysicalExpiry() {
        request.setCmd(swipe("E8", "66554433"));
        CardAnalysisRespVO result = service.analysisCard(request);
        assertTrue(result.getBaseIdMismatch());
        assertEquals("楼栋开锁失败，通卡基准ID过期", result.getExecuteResult());
        assertEquals("66554433", result.getBaseId());
        assertEquals(CARD_BASE, result.getCardBaseId());
        assertEquals(1, result.getStatus());
    }

    @Test
    void expiredPhysicalCardDoesNotAppearEffectiveBecauseTheRecordIsNewer() {
        String expired = CardExpiryTime.toHex(LocalDateTime.of(2020, 1, 1, 12, 0));
        request.setCmd1(request.getCmd1().replace(CardExpiryTime.toHex(EXPIRY), expired));
        CardAnalysisRespVO result = service.analysisCard(request);
        assertEquals(0, result.getStatus());
        assertEquals("2020-01-01 12:00:00", result.getCardUtcTime());
        assertTrue(result.getAnalysisWarning().contains("有效期已过"));
        assertTrue(result.getAnalysisWarning().contains("与最新发卡记录不一致"));
        assertEquals(1, record.getStatus());
    }

    @Test
    void missingEmptyAndDuplicatedLogsKeepCardDataWithoutASwipe() {
        for (String log : new String[] {null, "FF".repeat(48), request.getCmd1()}) {
            request.setCmd(log);
            CardAnalysisRespVO result = service.analysisCard(request);
            assertEquals("0A", result.getFunctionMode());
            assertNotNull(result.getLogAnalysisWarning());
            assertNull(result.getUtcTime());
            assertNull(result.getCardMac());
            assertNull(result.getExecuteResult());
        }
        verifyNoInteractions(rooms);
    }

    @Test
    void wrongStoreCannotPublishDetailsAndMissingRecordStillOpensAnHonestAnalysis() {
        request.setCmd(swipe("01", CARD_BASE));
        record.setStoreId(STORE + 1);
        assertEquals(CARD_RECORD_STORE_NOT_MATCH.getCode(),
                assertThrows(ServiceException.class, () -> service.analysisCard(request)).getCode());
        when(records.selectLatestByCardNumberAndStoreId(UID, STORE)).thenReturn(null);
        CardAnalysisRespVO result = service.analysisCard(request);
        assertFalse(result.getRecordFound());
        assertEquals("ISSUANCE_RECORD", result.getAnalysisSource());
        assertEquals(CARD_ANALYSIS_NO_ISSUANCE_RECORD.getCode(), result.getAnalysisWarningCode());
        assertNull(result.getRoomNo());
        verifyNoInteractions(rooms);
    }

    @Test
    void finalCardIdentityAndPasswordMismatchesFailBeforeReadingRecords() {
        request.setFinalCardNumber("001122334456");
        assertEquals(CARD_ANALYSIS_CARD_CHANGED.getCode(), assertThrows(ServiceException.class,
                () -> service.analysisCard(request)).getCode());
        request.setFinalCardNumber(UID);
        request.setMismatchedSectors(java.util.List.of(5, 6));
        ServiceException mismatch = assertThrows(ServiceException.class, () -> service.analysisCard(request));
        assertEquals(CARD_ANALYSIS_SECTOR_PASSWORD_MISMATCH.getCode(), mismatch.getCode());
        assertTrue(mismatch.getMessage().contains("5、6"));
        request.setMismatchedSectors(java.util.List.of(7));
        assertEquals(CARD_DIAGNOSTIC_INVALID.getCode(), assertThrows(ServiceException.class,
                () -> service.analysisCard(request)).getCode());
        verifyNoInteractions(records, rooms);
    }

    @Test
    void emptyOrUnknownCardDataReturnsCodedWarningWithoutPretendingRecordIsPhysical() {
        for (String content : new String[] {"FF".repeat(48), "00".repeat(48), "12".repeat(48), "A4"}) {
            request.setCmd1(content);
            CardAnalysisRespVO result = service.analysisCard(request);
            assertEquals("ISSUANCE_RECORD", result.getAnalysisSource());
            assertNotNull(result.getAnalysisWarningCode());
            assertNotNull(result.getAnalysisWarning());
            assertNull(result.getFunctionMode());
        }
        verifyNoInteractions(rooms);
    }

    @Test
    void malformedOrUnavailableLogKeepsPhysicalCardDataAndBackendWarning() {
        request.setCmd("not hex");
        CardAnalysisRespVO result = service.analysisCard(request);
        assertEquals("PHYSICAL_CARD", result.getAnalysisSource());
        assertEquals("0A", result.getFunctionMode());
        assertEquals(CARD_ANALYSIS_LOG_UNAVAILABLE.getCode(), result.getLogAnalysisWarningCode());
        assertEquals(CARD_ANALYSIS_LOG_UNAVAILABLE.getMsg(), result.getLogAnalysisWarning());
        verifyNoInteractions(rooms);
    }
}
