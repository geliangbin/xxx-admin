package com.nexloko.lkl.module.hotel.service.cardrecord;

import com.nexloko.lkl.framework.common.exception.ServiceException;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.common.pojo.PageParam;
import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.github.yulichang.wrapper.MPJLambdaWrapper;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import com.nexloko.lkl.module.hotel.dal.dataobject.liveorder.LiveOrderDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.room.RoomDO;
import com.nexloko.lkl.module.hotel.controller.admin.cardrecord.vo.CardRecordPageReqVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.cardrecord.CardRecordDO;
import com.nexloko.lkl.module.hotel.dal.mysql.cardrecord.CardRecordMapper;
import com.nexloko.lkl.module.hotel.service.userstore.UserStoreService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CardRecordAuthorizationTest {
    @Mock private CardRecordMapper cardRecordMapper;
    @Mock private UserStoreService userStoreService;
    @InjectMocks private CardRecordServiceImpl service;
    @Test void guessedRecordIdCannotReadOrDeleteForeignCard() {
        CardRecordDO record = new CardRecordDO(); record.setId(7L); record.setStoreId(99L);
        when(cardRecordMapper.selectById(7L)).thenReturn(record);
        assertThrows(ServiceException.class, () -> service.getCardRecord(7L));
        assertThrows(ServiceException.class, () -> service.deleteCardRecordNew(7L));
        verify(cardRecordMapper, never()).update(any(), any());
    }
    @Test void noExplicitStoresCannotBecomeUnrestrictedCardPage() {
        assertEquals(0L, service.getCardRecordPage(new CardRecordPageReqVO()).getTotal());
        verifyNoInteractions(cardRecordMapper);
    }
    @Test void assignedStoresReachOnlyScopedCardPageSql() {
        CardRecordPageReqVO req = new CardRecordPageReqVO();
        java.util.List<Long> ids = java.util.Arrays.asList(47L,48L);
        when(userStoreService.getLoginAuthorizedStoreIds()).thenReturn(ids);
        PageResult<CardRecordDO> result = PageResult.empty();
        when(cardRecordMapper.selectPageInStores(req,ids)).thenReturn(result);
        assertSame(result, service.getCardRecordPage(req));
        verify(cardRecordMapper, never()).selectPage(any(CardRecordPageReqVO.class));
    }
    @Test void explicitForeignStorePageIsDeniedEvenWhenAnotherStoreAssigned() {
        CardRecordPageReqVO req = new CardRecordPageReqVO(); req.setStoreId(99L);
        assertThrows(ServiceException.class, () -> service.getCardRecordPage(req));
        verifyNoInteractions(cardRecordMapper);
    }
    @Test void cardMapperKeepsAssignedStorePredicateInSql() {
        for (Class<?> type : java.util.Arrays.asList(CardRecordDO.class,LiveOrderDO.class,RoomDO.class)) {
            TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(),""),type);
        }
        CardRecordPageReqVO req = new CardRecordPageReqVO();
        java.util.List<Long> ids = java.util.Arrays.asList(47L,48L);
        doCallRealMethod().when(cardRecordMapper).selectPageInStores(req,ids);
        when(cardRecordMapper.selectJoinPage(any(PageParam.class),eq(CardRecordDO.class),any(MPJLambdaWrapper.class)))
                .thenReturn(PageResult.empty());
        cardRecordMapper.selectPageInStores(req,ids);
        verify(cardRecordMapper).selectJoinPage(any(PageParam.class),eq(CardRecordDO.class),argThat(query ->
                query.getSqlSegment().contains("store_id IN")
                        && query.getParamNameValuePairs().values().containsAll(ids)));
    }
    @Test void foreignCardNumberStoreCannotBeQueried() {
        assertThrows(ServiceException.class, () -> service.getCardRecordByCardNumber("99", "000000000001"));
        verifyNoInteractions(cardRecordMapper);
    }
}
