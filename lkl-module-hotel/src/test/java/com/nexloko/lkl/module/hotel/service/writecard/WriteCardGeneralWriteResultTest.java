package com.nexloko.lkl.module.hotel.service.writecard;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.nexloko.lkl.module.hotel.constant.CardRecordStatusConstants;
import com.nexloko.lkl.module.hotel.controller.admin.writecard.vo.GeneralCardWriteResultReqVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.cardrecord.CardRecordDO;
import com.nexloko.lkl.module.hotel.dal.mysql.cardrecord.CardRecordMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/** 纯单元测试：本地发卡器交互由现场集成测试覆盖。 */
class WriteCardGeneralWriteResultTest {
    private WriteCardServiceImpl service;
    private CardRecordMapper mapper;

    @BeforeEach
    void setup() {
        service = new WriteCardServiceImpl();
        mapper = mock(CardRecordMapper.class);
        ReflectionTestUtils.setField(service, "cardRecordMapper", mapper);
    }

    private GeneralCardWriteResultReqVO request(boolean success) {
        GeneralCardWriteResultReqVO vo = new GeneralCardWriteResultReqVO();
        vo.setRecordId(5030L);
        vo.setStoreId(59L);
        vo.setCardNumber("00004B67E956");
        vo.setSuccess(success);
        vo.setFailReason("当前扇区密码验证失败");
        vo.setLocalCode("-1");
        return vo;
    }

    private CardRecordDO record(int status) {
        CardRecordDO row = new CardRecordDO();
        row.setId(5030L);
        row.setStoreId(59L);
        row.setCardNumber("00004B67E956");
        row.setType("写卡器发卡");
        row.setCardType("楼层卡");
        row.setStatus(status);
        row.setCardContent("{\"type\":\"writecard\"}");
        return row;
    }

    @Test
    void localSectorPasswordFailureMustBecomeFailedWithoutInvalidatingOldCard() {
        when(mapper.selectById(5030L)).thenReturn(record(CardRecordStatusConstants.PENDING_WRITE));
        when(mapper.update(any(CardRecordDO.class), any(Wrapper.class))).thenReturn(1);

        assertTrue(service.confirmGeneralCardWriteResult(request(false)));
        verify(mapper).update(argThat(row -> row != null
                && CardRecordStatusConstants.FAILED.equals(row.getStatus())
                && row.getCardContent().contains("当前扇区密码验证失败")), any(Wrapper.class));
        verify(mapper, never()).rewriteEffectiveByStoreIdAndCardNumber(any(), any(), any(), any());
    }

    @Test
    void successfulPhysicalWriteMarksEffectiveAndOnlyThenRewritesOldCard() {
        when(mapper.selectById(5030L)).thenReturn(record(CardRecordStatusConstants.PENDING_WRITE));
        when(mapper.update(any(CardRecordDO.class), any(Wrapper.class))).thenReturn(1);

        assertTrue(service.confirmGeneralCardWriteResult(request(true)));
        verify(mapper).update(argThat(row -> row != null
                && CardRecordStatusConstants.EFFECTIVE.equals(row.getStatus())), any(Wrapper.class));
        verify(mapper).rewriteEffectiveByStoreIdAndCardNumber(
                eq(59L), eq("00004B67E956"), eq(CardRecordStatusConstants.REWRITTEN), eq(5030L));
    }

    @Test
    void wrongStoreCannotModifyOtherStoreCards() {
        when(mapper.selectById(5030L)).thenReturn(record(CardRecordStatusConstants.PENDING_WRITE));
        GeneralCardWriteResultReqVO wrong = request(true);
        wrong.setStoreId(57L);
        assertFalse(service.confirmGeneralCardWriteResult(wrong));
        verify(mapper, never()).update(any(CardRecordDO.class), any(Wrapper.class));
    }

    @Test
    void failedTerminalStateCannotBeTurnedIntoEffectiveByLateCallback() {
        when(mapper.selectById(5030L)).thenReturn(record(CardRecordStatusConstants.FAILED));
        assertFalse(service.confirmGeneralCardWriteResult(request(true)));
        assertTrue(service.confirmGeneralCardWriteResult(request(false)));
        verify(mapper, never()).rewriteEffectiveByStoreIdAndCardNumber(any(), any(), any(), any());
    }
}
