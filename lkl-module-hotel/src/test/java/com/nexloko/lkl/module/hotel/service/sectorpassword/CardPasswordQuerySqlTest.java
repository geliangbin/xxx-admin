package com.nexloko.lkl.module.hotel.service.sectorpassword;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.extension.plugins.inner.DataPermissionInterceptor;
import com.nexloko.lkl.framework.common.exception.ServiceException;
import com.nexloko.lkl.module.hotel.controller.admin.writecard.vo.WriteCardPasswordPrepareReqVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.sectorpassword.CardSectorPasswordLogDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.sectorpassword.SingleCardPasswordConfigDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.store.StoreDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.writecard.WriteCardDO;
import com.nexloko.lkl.module.hotel.dal.mysql.sectorpassword.CardSectorPasswordLogMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.sectorpassword.SingleCardPasswordConfigMapper;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class CardPasswordQuerySqlTest {
    private static final String UID = "001122334455";
    private static final MybatisConfiguration MYBATIS = new MybatisConfiguration();
    private final CardSectorPasswordService service = spy(new CardSectorPasswordService());
    private final SingleCardPasswordConfigMapper configs = mock(SingleCardPasswordConfigMapper.class);
    private final CardSectorPasswordLogMapper logs = mock(CardSectorPasswordLogMapper.class);

    @BeforeAll
    static void registerMappers() {
        MYBATIS.addMapper(SingleCardPasswordConfigMapper.class);
        MYBATIS.addMapper(CardSectorPasswordLogMapper.class);
    }

    @BeforeEach
    void injectMappers() {
        ReflectionTestUtils.setField(service, "cardConfigMapper", configs);
        ReflectionTestUtils.setField(service, "cardSectorPasswordLogMapper", logs);
    }

    // selectOne delegates to selectList. Render its real mapped statement through the production parser.
    private static String render(Class<?> mapper, Wrapper<?> wrapper) {
        String id = mapper.getName() + ".selectList";
        String sql = MYBATIS.getMappedStatement(id).getBoundSql(Map.of("ew", wrapper)).getSql();
        return new DataPermissionInterceptor((where, statementId) -> where).parserSingle(sql, id);
    }

    @Test
    void latestCardConfigAndSectorOperationRemainOrderedAndLimitedAfterInterception() {
        when(configs.selectOne(any())).thenAnswer(call -> {
            String sql = render(SingleCardPasswordConfigMapper.class, call.getArgument(0));
            assertFalse(sql.contains("FOR UPDATE"), sql);
            assertTrue(sql.endsWith("ORDER BY id DESC LIMIT 1"), sql);
            return null;
        });
        when(logs.selectOne(any())).thenAnswer(call -> {
            String sql = render(CardSectorPasswordLogMapper.class, call.getArgument(0));
            assertFalse(sql.contains("FOR UPDATE"), sql);
            assertTrue(sql.endsWith("ORDER BY id DESC LIMIT 1"), sql);
            return null;
        });
        service.latestConfig(1L, UID);
        service.latestPhysicalOperation(1L, UID, 5);
        verify(configs).selectOne(any());
        verify(logs).selectOne(any());
    }

    @Test
    void preparingLatestVersionIgnoresHistoricalSelectionAndChecksPendingWritesUnderStoreLock() {
        StoreDO store = new StoreDO();
        store.setId(1L);
        store.setCardSector(5);
        doReturn(store).when(service).lockCardStore(1L);
        doReturn(new WriteCardDO()).when(service).resolveReader(any());
        String target = "123456ABCDEF";
        SingleCardPasswordConfigDO version = new SingleCardPasswordConfigDO();
        version.setId(7L);
        version.setNewPassword(target);
        when(configs.selectOne(any())).thenAnswer(call -> {
            String sql = render(SingleCardPasswordConfigMapper.class, call.getArgument(0));
            assertFalse(sql.contains("AND id = ?"), sql);
            assertTrue(sql.contains("store_id = ?") && sql.contains("card_number = ?"), sql);
            assertTrue(sql.endsWith("ORDER BY id DESC LIMIT 1"), sql);
            assertFalse(sql.contains("FOR UPDATE"), sql);
            return version;
        });
        java.util.concurrent.atomic.AtomicInteger lookups = new java.util.concurrent.atomic.AtomicInteger();
        when(logs.selectOne(any())).thenAnswer(call -> {
            String sql = render(CardSectorPasswordLogMapper.class, call.getArgument(0));
            assertTrue(sql.endsWith("LIMIT 1"), sql);
            assertFalse(sql.contains("FOR UPDATE"), sql);
            if (lookups.getAndIncrement() == 0) {
                assertTrue(sql.endsWith("ORDER BY id DESC LIMIT 1"), sql);
                CardSectorPasswordLogDO confirmed = new CardSectorPasswordLogDO();
                confirmed.setStatus("SUCCESS");
                confirmed.setNewPassword("FFFFFFFFFFFF");
                return confirmed;
            }
            assertTrue(sql.contains("status = ?"), sql);
            return new CardSectorPasswordLogDO();
        });
        WriteCardPasswordPrepareReqVO request = new WriteCardPasswordPrepareReqVO();
        request.setStoreId(1L);
        request.setConfigId(7L);
        request.setSector(5);
        request.setCardNumber(UID);
        request.setOldPassword("FFFFFFFFFFFF");
        request.setExpectedNewPassword(target);
        assertEquals(1_002_098_604, assertThrows(ServiceException.class, () -> service.prepare(request)).getCode());
        verify(configs).selectOne(any());
        verify(logs, times(2)).selectOne(any());
        org.mockito.InOrder order = inOrder(service, configs, logs);
        order.verify(service).lockCardStore(1L);
        order.verify(configs).selectOne(any());
        order.verify(logs, times(2)).selectOne(any());
    }
}
