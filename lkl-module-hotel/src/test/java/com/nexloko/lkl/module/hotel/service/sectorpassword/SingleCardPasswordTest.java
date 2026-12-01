package com.nexloko.lkl.module.hotel.service.sectorpassword;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import com.nexloko.lkl.framework.common.exception.ServiceException;
import com.nexloko.lkl.framework.security.core.LoginUser;
import com.nexloko.lkl.module.hotel.controller.admin.writecard.vo.*;
import com.nexloko.lkl.module.hotel.dal.dataobject.sectorpassword.*;
import com.nexloko.lkl.module.hotel.dal.dataobject.store.StoreDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.writecard.WriteCardDO;
import com.nexloko.lkl.module.hotel.dal.mysql.sectorpassword.*;
import com.nexloko.lkl.module.hotel.dal.mysql.store.StoreMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.writecard.WriteCardMapper;
import com.nexloko.lkl.module.hotel.service.userstore.UserStoreService;
import org.junit.jupiter.api.*;
import org.mockito.ArgumentCaptor;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class SingleCardPasswordTest {
    private static final String UID = "001122334455";
    private static final String TARGET = "123456ABCDEF";
    private final CardSectorPasswordService service = new CardSectorPasswordService();
    private final StoreMapper stores = mock(StoreMapper.class);
    private final WriteCardMapper readers = mock(WriteCardMapper.class);
    private final UserStoreService access = mock(UserStoreService.class);
    private final SingleCardPasswordConfigMapper configs = mock(SingleCardPasswordConfigMapper.class);
    private final CardSectorPasswordLogMapper physical = mock(CardSectorPasswordLogMapper.class);
    private final StoreDO store = new StoreDO();

    @BeforeAll
    static void initializeLambdaMetadata() {
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "unit-test");
        assistant.setCurrentNamespace("card-password-unit-test");
        TableInfoHelper.initTableInfo(assistant, CardSectorPasswordLogDO.class);
        TableInfoHelper.initTableInfo(assistant, SingleCardPasswordConfigDO.class);
    }

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(service, "storeMapper", stores);
        ReflectionTestUtils.setField(service, "writeCardMapper", readers);
        ReflectionTestUtils.setField(service, "userStoreService", access);
        ReflectionTestUtils.setField(service, "cardConfigMapper", configs);
        ReflectionTestUtils.setField(service, "cardSectorPasswordLogMapper", physical);
        LoginUser operator = new LoginUser();
        operator.setId(7L);
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(operator, null));
        store.setId(1L);
        store.setCardSector(5);
        store.setCardSectorPwd("888888888888");
        when(access.hasStorePermission(1L)).thenReturn(true);
        when(stores.selectById(1L)).thenReturn(store);
        when(stores.selectCardConfigForUpdate(1L)).thenReturn(store);
        WriteCardDO reader = new WriteCardDO();
        reader.setId(2L);
        reader.setDeviceMac("123412341234");
        when(readers.selectByIdAndStoreId(2L, 1L)).thenReturn(reader);
    }

    @AfterEach
    void clearOperator() {
        SecurityContextHolder.clearContext();
    }

    private WriteCardSectorPasswordReqVO configRequest() {
        WriteCardSectorPasswordReqVO req = new WriteCardSectorPasswordReqVO();
        req.setStoreId(1L);
        req.setCardNumber(UID);
        req.setCardSectorPwd(TARGET);
        return req;
    }

    private WriteCardPasswordPrepareReqVO writeRequest() {
        WriteCardPasswordPrepareReqVO req = new WriteCardPasswordPrepareReqVO();
        req.setId(2L);
        req.setStoreId(1L);
        req.setSector(6);
        req.setCardNumber(UID);
        req.setOldPassword("FFFFFFFFFFFF");
        req.setExpectedNewPassword(TARGET);
        return req;
    }

    @Test
    void firstConfigCreatesOnlyCardHistory() {
        service.updateFromReader(configRequest());
        ArgumentCaptor<SingleCardPasswordConfigDO> record = ArgumentCaptor.forClass(SingleCardPasswordConfigDO.class);
        verify(configs).insert(record.capture());
        assertEquals(UID, record.getValue().getCardNumber());
        assertEquals(1L, record.getValue().getStoreId());
        assertEquals(7L, record.getValue().getOperatorId());
        assertNull(record.getValue().getOldPassword());
        assertEquals(TARGET, record.getValue().getNewPassword());
        verify(stores, never()).updateById(any(StoreDO.class));
        verifyNoInteractions(physical);
    }

    @Test
    void staleSaveRejectsOverwritingPreviousCardVersion() {
        SingleCardPasswordConfigDO current = new SingleCardPasswordConfigDO();
        current.setId(4L);
        current.setNewPassword("111111111111");
        when(configs.selectOne(any())).thenReturn(current);
        assertThrows(ServiceException.class, () -> service.updateFromReader(configRequest()));
        verify(configs, never()).insert(any(SingleCardPasswordConfigDO.class));
    }

    @Test
    void missingCardConfigDoesNotUseStoreTarget() {
        assertNull(service.getCardConfig(1L, UID).getCardSectorPwd());
        assertNull(service.readContext(1L, UID, 5, true).getNewPassword());
        assertThrows(ServiceException.class, () -> service.prepare(writeRequest()));
        verify(physical, never()).insert(any(CardSectorPasswordLogDO.class));
    }

    @Test
    void manualWriteRecordsOnlyRequestedSectorWithoutChangingConfiguredTarget() {
        WriteCardPasswordPrepareReqVO req = writeRequest();
        req.setTargetMode("MANUAL");
        WriteCardPasswordPrepareRespVO prepared = service.prepare(req);
        assertEquals(TARGET, prepared.getNewPassword());
        ArgumentCaptor<CardSectorPasswordLogDO> record = ArgumentCaptor.forClass(CardSectorPasswordLogDO.class);
        verify(physical).insert(record.capture());
        assertEquals("CARD_MANUAL_KEY_A", record.getValue().getSource());
        assertEquals("PENDING", record.getValue().getStatus());
        assertEquals(UID, record.getValue().getCardNumber());
        assertEquals(6, record.getValue().getSector());
        verifyNoInteractions(configs);
        verify(stores, never()).updateById(any(StoreDO.class));
    }

    @Test
    void ordinaryIssuanceUsesOnlyConfirmedPhysicalKeysForTheExactCardAndSector() {
        CardSectorPasswordLogDO confirmed = new CardSectorPasswordLogDO();
        confirmed.setNewPassword(TARGET);
        when(physical.selectOne(any())).thenAnswer(call -> {
            LambdaQueryWrapper<?> query = call.getArgument(0);
            String clause = query.getSqlSegment();
            assertTrue(clause.contains("store_id =") && clause.contains("card_number =")
                    && clause.contains("sector =") && clause.contains("status IN"));
            assertTrue(query.getParamNameValuePairs().containsValue(UID));
            assertTrue(query.getParamNameValuePairs().containsValue(6));
            assertTrue(query.getParamNameValuePairs().containsValue(1L));
            assertTrue(query.getParamNameValuePairs().containsValue("SUCCESS"));
            assertTrue(query.getParamNameValuePairs().containsValue("SUCCESS_STALE_CONFIG"));
            assertFalse(query.getParamNameValuePairs().containsValue("PENDING"));
            assertFalse(query.getParamNameValuePairs().containsValue("UNKNOWN"));
            return confirmed;
        });
        assertEquals(TARGET, service.resolveAppliedPassword(store, UID, 6));
        assertEquals(store.getCardSectorPwd(), service.resolveAppliedPassword(store, null, 5));
        verifyNoInteractions(configs);
    }

    @Test
    void unauthorizedStoreCannotReadOrWriteConfiguration() {
        when(access.hasStorePermission(1L)).thenReturn(false);
        assertThrows(ServiceException.class, () -> service.updateFromReader(configRequest()));
        assertThrows(ServiceException.class, () -> service.getCardConfig(1L, UID));
        verifyNoInteractions(configs, physical, stores);
    }

    private SingleCardPasswordConfigDO latestConfig(String old) {
        SingleCardPasswordConfigDO config = new SingleCardPasswordConfigDO();
        config.setId(19L);
        config.setNewPassword(TARGET);
        config.setOldPassword(old);
        when(configs.selectOne(any())).thenReturn(config);
        return config;
    }

    private WriteCardPasswordPrepareReqVO automaticRequest() {
        WriteCardPasswordPrepareReqVO req = writeRequest();
        req.setTargetMode("LATEST");
        req.setOldPassword(null);
        req.setConfigId(19L);
        return req;
    }

    @Test
    void latestContextReturnsOnlyTheLatestTargetAndNeverReadsPhysicalOrConfigHistory() {
        latestConfig("101010101010");
        WriteCardPasswordReadContextRespVO context = service.readContext(1L, UID, 5, true);
        assertEquals(Boolean.TRUE, context.getLatestConfigOnly());
        assertEquals(java.util.List.of(TARGET), context.getCandidatePasswords());
        assertEquals(19L, context.getConfigId());
        verify(configs, never()).selectList(any());
        verifyNoInteractions(physical);
    }

    @Test
    void missingOldKeyAmbiguousWriteAndActiveReservationCannotStartAnotherWrite() {
        SingleCardPasswordConfigDO config = latestConfig(null);
        WriteCardPasswordPrepareReqVO req = automaticRequest();
        assertEquals(1_002_098_614, assertThrows(ServiceException.class, () -> service.prepare(req)).getCode());
        config.setOldPassword("101010101010");
        CardSectorPasswordLogDO last = new CardSectorPasswordLogDO();
        last.setStatus("UNKNOWN");
        when(physical.selectOne(any())).thenReturn(last);
        assertNotEquals(1_002_098_614, assertThrows(ServiceException.class, () -> service.prepare(req)).getCode());
        last.setStatus("PENDING");
        last.setCreateTime(java.time.LocalDateTime.now());
        assertThrows(ServiceException.class, () -> service.prepare(req));
        last.setCreateTime(java.time.LocalDateTime.now().minusDays(1));
        assertThrows(ServiceException.class, () -> service.prepare(req));
        verify(physical, never()).insert(any(CardSectorPasswordLogDO.class));
    }

    @Test
    void definitiveFailureOnlyReusesTheCredentialApprovedForThisExactVersion() {
        latestConfig("111111111111");
        CardSectorPasswordLogDO last = new CardSectorPasswordLogDO();
        last.setSource("CARD_AUTO_KEY_A");
        last.setStatus("FAILED");
        last.setOldPassword("121212121212");
        last.setTargetDigest(CardSectorPasswordService.digest("19:" + TARGET));
        when(physical.selectOne(any())).thenReturn(last, null);
        assertEquals(last.getOldPassword(), service.prepare(automaticRequest()).getOldPassword());
        last.setTargetDigest(CardSectorPasswordService.digest("18:" + TARGET));
        when(physical.selectOne(any())).thenReturn(last);
        assertThrows(ServiceException.class, () -> service.prepare(automaticRequest()));
    }

    @Test
    void automaticPrepareUsesTheLastConfirmedKeyForThatSectorBeforeTheConfigRowsOldKey() {
        latestConfig("101010101010");
        CardSectorPasswordLogDO last = new CardSectorPasswordLogDO();
        last.setStatus("SUCCESS_STALE_CONFIG");
        last.setNewPassword("121212121212");
        when(physical.selectOne(any())).thenReturn(last, null);
        assertEquals(last.getNewPassword(), service.prepare(automaticRequest()).getOldPassword());
        last.setNewPassword(TARGET);
        when(physical.selectOne(any())).thenReturn(last);
        assertThrows(ServiceException.class, () -> service.prepare(automaticRequest()));
    }

    @Test
    void cancellationIsIdempotentOnlyForThePreparingOperatorBeforeDispatch() {
        latestConfig("101010101010");
        WriteCardPasswordPrepareRespVO prepared = service.prepare(automaticRequest());
        ArgumentCaptor<CardSectorPasswordLogDO> logged = ArgumentCaptor.forClass(CardSectorPasswordLogDO.class);
        verify(physical).insert(logged.capture());
        CardSectorPasswordLogDO entry = logged.getValue();
        when(physical.selectOperationForUpdate(1L, prepared.getOperationId())).thenReturn(entry);
        when(physical.updateById(entry)).thenReturn(1);
        WriteCardPasswordResultReqVO req = new WriteCardPasswordResultReqVO();
        req.setStoreId(1L);
        req.setOperationId(prepared.getOperationId());
        req.setCancelledBeforeDispatch(true);
        entry.setOperatorId(8L);
        assertThrows(ServiceException.class, () -> service.recordCardResult(req));
        entry.setOperatorId(7L);
        req.setResponseHex("01");
        assertThrows(ServiceException.class, () -> service.recordCardResult(req));
        req.setResponseHex(null);
        entry.setStatus("UNKNOWN");
        assertThrows(ServiceException.class, () -> service.recordCardResult(req));
        entry.setStatus("PENDING");
        assertEquals("CANCELLED", service.recordCardResult(req).getStatus());
        assertEquals("CANCELLED", service.recordCardResult(req).getStatus());
        verify(physical, times(1)).updateById(entry);
        req.setCancelledBeforeDispatch(false);
        assertThrows(ServiceException.class, () -> service.recordCardResult(req));
        when(physical.selectOne(any())).thenReturn(entry, null);
        assertEquals(prepared.getOldPassword(), service.prepare(automaticRequest()).getOldPassword());
    }

    @Test
    void missingOldKeyInLegacyRequestNeverDefaultsToAFactoryPassword() {
        WriteCardPasswordPrepareReqVO req = writeRequest();
        req.setOldPassword(null);
        assertFalse(req.isOldPasswordProvided());
        assertThrows(ServiceException.class, () -> service.prepare(req));
        verify(physical, never()).insert(any(CardSectorPasswordLogDO.class));
    }

    @Test
    void automaticPrepareRechecksLatestVersionAndTransitionKeyUnderLock() {
        String old = "101010101010";
        store.setCardSectorPwd("invalid-unrelated-store-default");
        SingleCardPasswordConfigDO config = latestConfig(old);
        WriteCardPasswordPrepareReqVO req = writeRequest();
        req.setTargetMode("LATEST");
        req.setOldPassword(old);
        req.setConfigId(18L);
        assertThrows(ServiceException.class, () -> service.prepare(req));
        req.setConfigId(config.getId());
        req.setOldPassword("121212121212");
        assertThrows(ServiceException.class, () -> service.prepare(req));
        verify(physical, never()).insert(any(CardSectorPasswordLogDO.class));
        req.setOldPassword(null);
        WriteCardPasswordPrepareRespVO command = service.prepare(req);
        assertEquals(old, command.getOldPassword());
        assertEquals(TARGET, command.getNewPassword());
        ArgumentCaptor<CardSectorPasswordLogDO> logged = ArgumentCaptor.forClass(CardSectorPasswordLogDO.class);
        verify(physical).insert(logged.capture());
        assertEquals(CardSectorPasswordService.digest("19:" + TARGET), logged.getValue().getTargetDigest());
        assertEquals("CARD_AUTO_KEY_A", logged.getValue().getSource());
        assertEquals("PENDING", logged.getValue().getStatus());
    }
}
