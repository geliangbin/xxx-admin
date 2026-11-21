package com.nexloko.lkl.module.hotel.controller.admin.cardrecord;

import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.module.hotel.controller.admin.cardrecord.vo.CardRecordPageReqVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.cardrecord.CardRecordDO;
import com.nexloko.lkl.module.hotel.service.cardrecord.CardRecordService;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** Historical card payloads must remain evidence, not be rewritten with the latest store credentials. */
class CardRecordCurrentPasswordTest {
    @Test void historicalCardPayloadIsPreservedWhenListingRecords() {
        CardRecordController controller = new CardRecordController();
        CardRecordService records = mock(CardRecordService.class);
        ReflectionTestUtils.setField(controller, "cardRecordService", records);
        CardRecordDO first = new CardRecordDO(); first.setId(1L); first.setStoreId(7L);
        String historicalPayload = "{\"sector_pwd\":\"FFFFFFFFFFFF\"}";
        first.setCardContent(historicalPayload);
        CardRecordDO second = new CardRecordDO(); second.setId(2L); second.setStoreId(7L);
        CardRecordPageReqVO request = new CardRecordPageReqVO(); request.setStoreId(7L);
        when(records.getCardRecordPage(request)).thenReturn(new PageResult<>(List.of(first, second), 2L));
        var result = controller.getCardRecordPage(request).getData();
        assertEquals(2L, result.getTotal());
        assertEquals(historicalPayload, result.getList().get(0).getCardContent());
        assertEquals(historicalPayload, first.getCardContent());
        verify(records).getCardRecordPage(request);
        verifyNoMoreInteractions(records);
    }
}
