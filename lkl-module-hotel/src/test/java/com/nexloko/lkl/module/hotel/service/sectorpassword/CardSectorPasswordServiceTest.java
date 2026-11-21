package com.nexloko.lkl.module.hotel.service.sectorpassword;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.nexloko.lkl.framework.common.biz.system.permission.PermissionCommonApi;
import com.nexloko.lkl.framework.common.exception.ServiceException;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.security.core.LoginUser;
import com.nexloko.lkl.framework.security.core.util.SecurityFrameworkUtils;
import com.nexloko.lkl.framework.tenant.core.context.TenantContextHolder;
import com.nexloko.lkl.framework.tenant.core.util.TenantUtils;
import com.nexloko.lkl.module.hotel.controller.admin.store.vo.StoreCardConfigSaveReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.store.vo.StoreSaveReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.writecard.vo.*;
import com.nexloko.lkl.module.hotel.dal.dataobject.brand.BrandDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.sectorpassword.CardSectorPasswordLogDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.store.StoreDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.writecard.WriteCardDO;
import com.nexloko.lkl.module.hotel.dal.mysql.brand.BrandMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.sectorpassword.CardSectorPasswordLogMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.store.StoreMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.writecard.WriteCardMapper;
import com.nexloko.lkl.module.hotel.service.store.StoreServiceImpl;
import com.nexloko.lkl.module.hotel.service.userstore.UserStoreService;
import com.nexloko.lkl.module.hotel.util.CardWriteConfigUtil;
import com.nexloko.lkl.module.system.service.permission.PermissionService;
import com.nexloko.lkl.module.system.service.dept.DeptService;
import com.nexloko.lkl.module.system.dal.dataobject.dept.DeptDO;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class CardSectorPasswordServiceTest {
    private CardSectorPasswordService service;
    private StoreMapper stores;
    private WriteCardMapper readers;
    private CardSectorPasswordLogMapper logs;
    private UserStoreService permissions;
    private CardSectorPasswordPermission passwordPermission;
    private StoreDO store;
    private WriteCardDO reader;
    private CardSectorPasswordLogDO prepared;

    @BeforeEach
    void setup() {
        for (Class<?> type : List.of(StoreDO.class, WriteCardDO.class, CardSectorPasswordLogDO.class)) {
            TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), "test"), type);
        }
        LoginUser login = new LoginUser(); login.setId(42L);
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(login, null));
        service = new CardSectorPasswordService(); stores = mock(StoreMapper.class);
        readers = mock(WriteCardMapper.class); logs = mock(CardSectorPasswordLogMapper.class);
        permissions = mock(UserStoreService.class);
        passwordPermission = mock(CardSectorPasswordPermission.class);
        when(passwordPermission.canManageUnifiedPassword()).thenReturn(true);
        ReflectionTestUtils.setField(service, "passwordPermission", passwordPermission);
        ReflectionTestUtils.setField(service, "storeMapper", stores);
        ReflectionTestUtils.setField(service, "writeCardMapper", readers);
        ReflectionTestUtils.setField(service, "cardSectorPasswordLogMapper", logs);
        ReflectionTestUtils.setField(service, "userStoreService", permissions);
        store = new StoreDO(); store.setId(7L); store.setBrandId(1); store.setCardSector(5);
        store.setCardSectorPwd("179401466986");
        store.setBaseIdGeneral("12345678"); store.setBaseIdCustomer("12345678");
        store.setBaseIdFloor("12345678"); store.setBaseIdBuild("12345678");
        reader = new WriteCardDO(); reader.setId(9L); reader.setStoreId(7L); reader.setDeviceMac("112233445566");
        when(permissions.hasStorePermission(7L)).thenReturn(true);
        when(stores.selectCardConfigForUpdate(7L)).thenReturn(store);
        when(stores.selectById(7L)).thenReturn(store);
        when(stores.updateById(any(StoreDO.class))).thenReturn(1);
        when(readers.selectByIdAndStoreId(9L, 7L)).thenReturn(reader);
        when(logs.insert(any(CardSectorPasswordLogDO.class))).thenAnswer(call -> {
            CardSectorPasswordLogDO entry = call.getArgument(0); entry.setId(1L); prepared = entry; return 1;
        });
        when(logs.selectOperationForUpdate(eq(7L), anyString())).thenAnswer(call -> prepared);
    }

    @AfterEach void clearSecurity() { SecurityContextHolder.clearContext(); }

    @Test void strictSixByteKeysAndSafeLegacyDefault() {
        assertEquals("FFFFFFFFFFFF", CardWriteConfigUtil.normalizeSectorPwd(null));
        assertEquals("FFFFFFFFFFFF", CardWriteConfigUtil.normalizeSectorPwd("FFFFFFFFFFFFFFFF"));
        assertEquals("ABCDEF123456", CardWriteConfigUtil.normalizeSectorPwd("abcdef123456"));
        for (String invalid : List.of("0123456789ABCDEF", "GG179401466986", "17:94:01:46:69:86", "not a password", "0x179401466986")) {
            assertThrows(ServiceException.class, () -> CardWriteConfigUtil.normalizeSectorPwd(invalid));
        }
    }

    @Test void readContextPrioritizesLatestAndKnownCardKeysIncludingUncertainOperations() {
        CardSectorPasswordLogDO pending = history("abcdef123456", "123456789ABC");
        pending.setStatus("PENDING");
        CardSectorPasswordLogDO unknown = history("AABBCCDDEEFF", "112233445566");
        unknown.setStatus("UNKNOWN");
        when(logs.selectList(any(Wrapper.class))).thenReturn(List.of(pending), List.of(unknown,
                history("GGGGGGGGGGGG", "FFFFFFFFFFFFFFFF"), history(null, "")));
        WriteCardPasswordReadContextRespVO context = service.readContext(7L, "AABBCCDDEEFF");
        assertEquals(7L, context.getStoreId());
        assertEquals(5, context.getSector());
        assertEquals("179401466986", context.getNewPassword());
        assertEquals(List.of("179401466986", "FFFFFFFFFFFF", "ABCDEF123456", "123456789ABC",
                "AABBCCDDEEFF", "112233445566"), context.getCandidatePasswords());
        assertFalse(context.getHistoryTruncated());
        assertFalse(context.toString().contains("ABCDEF123456"));
        assertFalse(context.toString().contains("179401466986"));
        verify(stores, never()).updateById(any(StoreDO.class));
        verify(logs, never()).insert(any(CardSectorPasswordLogDO.class));
    }

    @Test void readContextHistoryQueriesRetainStoreAndCardBoundaries() {
        when(logs.selectList(any(Wrapper.class))).thenReturn(List.of());
        service.readContext(7L, "AABBCCDDEEFF");
        ArgumentCaptor<Wrapper> queries = ArgumentCaptor.forClass(Wrapper.class);
        verify(logs, times(2)).selectList(queries.capture());
        LambdaQueryWrapper<?> cardQuery = (LambdaQueryWrapper<?>) queries.getAllValues().get(0);
        LambdaQueryWrapper<?> storeQuery = (LambdaQueryWrapper<?>) queries.getAllValues().get(1);
        String cardSql = cardQuery.getSqlSegment();
        String storeSql = storeQuery.getSqlSegment();
        assertTrue(cardSql.contains("store_id ="));
        assertTrue(cardSql.contains("card_number ="));
        assertTrue(cardSql.contains("sector ="));
        assertTrue(cardSql.contains("LIMIT 251"));
        assertTrue(storeSql.contains("store_id ="));
        assertTrue(storeSql.contains("source IN"));
        assertTrue(storeSql.contains("card_number IS NULL"));
        assertTrue(storeSql.contains("card_number <>"));
        assertFalse(cardSql.contains("status ="));
        assertFalse(storeSql.contains("status ="));
        assertTrue(cardQuery.getParamNameValuePairs().containsValue(7L));
        assertTrue(cardQuery.getParamNameValuePairs().containsValue("AABBCCDDEEFF"));
        assertTrue(storeQuery.getParamNameValuePairs().containsValue("STORE_CARD_CONFIG"));
    }

    @Test void readContextCapsUniqueKeysAndReportsTruncatedHistory() {
        List<CardSectorPasswordLogDO> history = new ArrayList<>();
        for (int i = 1; i <= 100; i++) history.add(history(String.format("%012X", i), null));
        when(logs.selectList(any(Wrapper.class))).thenReturn(history);
        WriteCardPasswordReadContextRespVO context = service.readContext(7L, null);
        assertEquals(64, context.getCandidatePasswords().size());
        assertTrue(context.getHistoryTruncated());
        assertEquals("179401466986", context.getCandidatePasswords().get(0));
        assertEquals("FFFFFFFFFFFF", context.getCandidatePasswords().get(1));
    }

    @Test void historySentinelReportsRowsNotLoadedEvenWhenKeysRepeat() {
        List<CardSectorPasswordLogDO> history = new ArrayList<>();
        for (int i = 0; i < 501; i++) history.add(history("FFFFFFFFFFFF", null));
        when(logs.selectList(any(Wrapper.class))).thenReturn(history);
        WriteCardPasswordReadContextRespVO context = service.readContext(7L, null);
        assertEquals(2, context.getCandidatePasswords().size());
        assertTrue(context.getHistoryTruncated());
    }

    @Test void readContextRequiresStoreAccessAndNonPlaceholderUid() {
        when(permissions.hasStorePermission(7L)).thenReturn(false);
        assertThrows(ServiceException.class, () -> service.readContext(7L, null));
        verifyNoInteractions(stores, logs);
        when(permissions.hasStorePermission(7L)).thenReturn(true);
        for (String invalid : List.of("000000000000", "FFFFFFFFFFFF", "AABB", "GGGGGGGGGGGG")) {
            assertThrows(ServiceException.class, () -> service.readContext(7L, invalid));
        }
        verifyNoInteractions(logs);
    }

    @Test void physicalReadAndPrepareRejectAnyConfiguredSectorOtherThanFive() {
        store.setCardSector(6);
        assertThrows(ServiceException.class, () -> service.readContext(7L, null));
        assertThrows(ServiceException.class, () -> service.prepare(prepareRequest()));
        verifyNoInteractions(logs, readers);
    }

    @Test void globalEntryUpdatesStoreAndAuditWithoutPerReaderConfiguration() {
        WriteCardSectorPasswordReqVO req = configChange("179401466986", "123456789ABC");
        service.updateFromReader(req);
        ArgumentCaptor<StoreDO> update = ArgumentCaptor.forClass(StoreDO.class);
        verify(stores).updateById(update.capture());
        assertEquals("123456789ABC", update.getValue().getCardSectorPwd());
        verifyNoInteractions(readers);
        assertEquals("179401466986", prepared.getOldPassword());
        assertEquals("123456789ABC", prepared.getNewPassword());
        assertEquals("42", prepared.getOperatorName());
        assertEquals("READER_CONFIG", prepared.getSource());
        assertEquals("SUCCESS", prepared.getStatus());
        assertFalse(prepared.getMessage().contains("123456789ABC"));
    }

    @Test void staleReaderConfigurationCannotOverwriteNewerKey() {
        assertThrows(ServiceException.class, () -> service.updateFromReader(configChange("FFFFFFFFFFFF", "123456789ABC")));
        verify(stores, never()).updateById(any(StoreDO.class));
        verify(logs, never()).insert(any(CardSectorPasswordLogDO.class));
    }

    @Test void unauthorizedStoreAndWrongReaderAreRejectedBeforeWrites() {
        when(permissions.hasStorePermission(7L)).thenReturn(false);
        assertThrows(ServiceException.class, () -> service.updateFromReader(configChange("179401466986", "123456789ABC")));
        verifyNoInteractions(readers);
        when(permissions.hasStorePermission(7L)).thenReturn(true);
        when(readers.selectByIdAndStoreId(9L, 7L)).thenReturn(null);
        assertThrows(ServiceException.class, () -> service.prepare(prepareRequest()));
        verify(stores, never()).updateById(any(StoreDO.class));
    }

    @Test void prepareReadsLatestStoreKeyAndDefinesBodyWithoutInventingUsbCrc() {
        WriteCardPasswordPrepareRespVO result = service.prepare(prepareRequest());
        assertEquals("179401466986", result.getNewPassword());
        assertEquals("B2A20301" + result.getCommandId() + "05FFFFFFFFFFFF179401466986", result.getCommandBodyHex());
        assertEquals(42, result.getCommandBodyHex().length());
        assertEquals("PENDING", prepared.getStatus());
        assertNotNull(prepared.getTargetDigest());
        assertEquals("FFFFFFFFFFFF", prepared.getOldPassword());
        assertEquals("179401466986", prepared.getNewPassword());
        assertFalse(prepared.toString().contains("179401466986"));
    }

    @Test void roomStatusCanResolveDeviceByMacWithoutReaderRowId() {
        WriteCardPasswordPrepareReqVO req = prepareRequest(); req.setId(null); req.setDeviceMac("112233445566");
        when(readers.selectListByStoreIdAndDeviceMac(7L, "112233445566")).thenReturn(List.of(reader));
        assertEquals("179401466986", service.prepare(req).getNewPassword());
        assertEquals(9L, prepared.getWriteCardId());
        assertEquals("112233445566", prepared.getDeviceMac());
        when(readers.selectListByStoreIdAndDeviceMac(7L, "112233445566")).thenReturn(List.of());
        assertThrows(ServiceException.class, () -> service.prepare(req));
    }

    @Test void absentOrInvalidCardUidCannotCreateOperation() {
        for (String uid : List.of("000000000000", "FFFFFFFFFFFF", "1111", "GGGGGGGGGGGG")) {
            WriteCardPasswordPrepareReqVO req = prepareRequest(); req.setCardNumber(uid);
            assertThrows(ServiceException.class, () -> service.prepare(req));
        }
        verifyNoInteractions(logs);
    }

    @Test void successRequiresMatchingDeviceFrameAndFreshKeyReadback() {
        service.prepare(prepareRequest());
        WriteCardPasswordResultReqVO req = resultRequest("01");
        assertEquals("SUCCESS", service.recordCardResult(req).getStatus());
        assertEquals("SUCCESS", prepared.getStatus());
    }

    @Test void missingCrcOrFreshKeyReadbackRemainsUnknown() {
        for (int missing = 0; missing < 4; missing++) {
            service.prepare(prepareRequest()); WriteCardPasswordResultReqVO req = resultRequest("01");
            if (missing == 0) req.setDriverCrcVerified(false);
            if (missing == 1) req.setNewPasswordReadVerified(false);
            if (missing == 2) req.setVerifiedCardUid("AABBCCDDEE00");
            if (missing == 3) req.setVerifiedSector(6);
            assertEquals("UNKNOWN", service.recordCardResult(req).getStatus());
        }
    }

    @Test void mismatchedFrameIdentityOrTruncatedReplyNeverConfirmsSuccess() {
        for (String frame : List.of("B3A20301", "B3A2030100000000AABBCCDDEEFF05" + "00".repeat(49),
                "B3A20301XXXXXXXXAABBCCDDEEFF05" + "00".repeat(49))) {
            service.prepare(prepareRequest()); WriteCardPasswordResultReqVO req = resultRequest("01"); req.setResponseHex(frame);
            assertEquals("UNKNOWN", service.recordCardResult(req).getStatus());
        }
    }

    @Test void trustworthyHardwareFailureIsDistinctFromMissingReply() {
        service.prepare(prepareRequest());
        assertEquals("FAILED", service.recordCardResult(resultRequest("0B")).getStatus());
        service.prepare(prepareRequest()); WriteCardPasswordResultReqVO empty = resultRequest("01"); empty.setResponseHex(null);
        assertEquals("UNKNOWN", service.recordCardResult(empty).getStatus());
    }

    @Test void hardwareFailureWithPlaceholderUidIsStillAConfirmedFailure() {
        service.prepare(prepareRequest());
        WriteCardPasswordResultReqVO req = resultRequest("0C");
        req.setResponseHex(withUsbChecksum("B3A2030C" + prepared.getCommandId() + "00000000000000" + "00".repeat(48)));
        req.setNewPasswordReadVerified(false);
        assertEquals("FAILED", service.recordCardResult(req).getStatus());
    }

    @Test void corruptedChecksumCannotConfirmSuccessDespiteDriverFlags() {
        service.prepare(prepareRequest());
        WriteCardPasswordResultReqVO req = resultRequest("01");
        String validFrame = req.getResponseHex();
        String invalidChecksum = validFrame.endsWith("00") ? "01" : "00";
        req.setResponseHex(validFrame.substring(0, 126) + invalidChecksum);
        assertEquals("UNKNOWN", service.recordCardResult(req).getStatus());
        assertTrue(prepared.getMessage().contains("校验和"));
    }

    @Test void unchangedCardPasswordDoesNotCreatePendingOperation() {
        WriteCardPasswordPrepareReqVO req = prepareRequest(); req.setOldPassword("179401466986");
        assertThrows(ServiceException.class, () -> service.prepare(req));
        verifyNoInteractions(logs);
    }

    @Test void resultRetryIsIdempotentButChangedEvidenceCannotRewriteHistory() {
        service.prepare(prepareRequest()); WriteCardPasswordResultReqVO req = resultRequest("01");
        service.recordCardResult(req);
        assertEquals("SUCCESS", service.recordCardResult(req).getStatus());
        verify(logs, times(1)).updateById(any(CardSectorPasswordLogDO.class));
        req.setNewPasswordReadVerified(false);
        assertThrows(ServiceException.class, () -> service.recordCardResult(req));
    }

    @Test void configurationChangedDuringHardwareCallIsReportedToOperator() {
        service.prepare(prepareRequest()); WriteCardPasswordResultReqVO req = resultRequest("01");
        store.setCardSector(6);
        assertEquals("SUCCESS_STALE_CONFIG", service.recordCardResult(req).getStatus());
        store.setCardSector(5);
        service.prepare(prepareRequest()); req = resultRequest("01"); store.setCardSectorPwd("123456789ABC");
        assertEquals("SUCCESS_STALE_CONFIG", service.recordCardResult(req).getStatus());
    }

    @Test void anotherOperatorCannotSubmitPreparedOperation() {
        service.prepare(prepareRequest()); prepared.setOperatorId(99L);
        assertThrows(ServiceException.class, () -> service.recordCardResult(resultRequest("01")));
        verify(logs, never()).updateById(any(CardSectorPasswordLogDO.class));
    }

    @Test void stalePendingLogIsDisplayedAsUnknownWithoutClaimingFailure() {
        service.prepare(prepareRequest()); prepared.setCreateTime(LocalDateTime.now().minusMinutes(11));
        when(logs.selectPage(any(com.nexloko.lkl.framework.common.pojo.PageParam.class), any(Wrapper.class)))
                .thenReturn(new PageResult<>(List.of(prepared), 1L));
        WriteCardPasswordLogPageReqVO req = new WriteCardPasswordLogPageReqVO(); req.setStoreId(7L);
        assertEquals("UNKNOWN", service.getLogPage(req).getList().get(0).getStatus());
        verify(logs, never()).updateById(any(CardSectorPasswordLogDO.class));
    }

    @Test void theUnifiedGrantIsCheckedInTheLoginTenantAndDoesNotGrantPhysicalCardAccess() {
        PermissionCommonApi api = mock(PermissionCommonApi.class);
        CardSectorPasswordPermission unified = new CardSectorPasswordPermission(api);
        PhysicalCardPasswordPermission physical = new PhysicalCardPasswordPermission(unified);
        LoginUser user = SecurityFrameworkUtils.getLoginUser();
        user.setTenantId(3L);
        user.setVisitTenantId(9L);
        when(api.hasAnyPermissions(42L, "hotel:write-card:unified-sector-password"))
                .thenAnswer(call -> Long.valueOf(3L).equals(TenantContextHolder.getTenantId()));

        TenantUtils.execute(9L, () -> {
            assertTrue(unified.canManageUnifiedPassword());
            assertFalse(physical.isGranted());
            assertEquals(Long.valueOf(9L), TenantContextHolder.getTenantId());
        });
    }

    @Test void bothStoreSavePathsUseSharedStoreAndAudit() {
        StoreServiceImpl storeService = storeService();
        StoreCardConfigSaveReqVO config = new StoreCardConfigSaveReqVO(); config.setStoreId(7L); config.setCardSector(5);
        config.setCardSectorPwd("123456789ABC"); config.setExpectedCardSectorPwd("179401466986");
        storeService.updateStoreCardConfig(config);
        assertEquals("STORE_CARD_CONFIG", prepared.getSource());
        StoreSaveReqVO form = new StoreSaveReqVO(); form.setId(7L); form.setBrandId(1); form.setName("test");
        form.setCardSectorPwd("123456789ABC"); form.setExpectedCardSectorPwd("179401466986");
        storeService.updateStore(form);
        assertEquals("STORE_CONFIG", prepared.getSource());
        verifyNoInteractions(readers);
        verify(logs, times(2)).insert(any(CardSectorPasswordLogDO.class));
    }

    @Test void ordinaryStoreUpdatesCannotChangeThePasswordWithoutTheButtonGrant() {
        when(passwordPermission.canManageUnifiedPassword()).thenReturn(false);
        StoreServiceImpl storeService = storeService();
        StoreCardConfigSaveReqVO config = new StoreCardConfigSaveReqVO();
        config.setStoreId(7L);
        config.setCardSectorPwd("123456789ABC");
        config.setExpectedCardSectorPwd(store.getCardSectorPwd());
        assertThrows(AccessDeniedException.class, () -> storeService.updateStoreCardConfig(config));

        StoreSaveReqVO form = new StoreSaveReqVO();
        form.setId(7L);
        form.setCardSectorPwd(config.getCardSectorPwd());
        form.setExpectedCardSectorPwd(store.getCardSectorPwd());
        assertThrows(AccessDeniedException.class, () -> storeService.updateStore(form));
        verify(stores, never()).updateById(any(StoreDO.class));
        verifyNoInteractions(logs);
    }

    @Test void unchangedOrOmittedPasswordsAllowOtherStoreEditsWithoutTheButtonGrant() {
        when(passwordPermission.canManageUnifiedPassword()).thenReturn(false);
        StoreServiceImpl storeService = storeService();
        StoreCardConfigSaveReqVO config = new StoreCardConfigSaveReqVO();
        config.setStoreId(7L);
        config.setCardSector(6);
        storeService.updateStoreCardConfig(config);

        StoreSaveReqVO form = new StoreSaveReqVO();
        form.setId(7L);
        form.setBrandId(1);
        form.setName("test");
        form.setCardSectorPwd(store.getCardSectorPwd());
        storeService.updateStore(form);
        verify(stores, times(2)).updateById(any(StoreDO.class));
        verifyNoInteractions(logs);
    }

    @Test void unifiedConfigReadsOnlyTheAccessibleStoreAndSupportsItsConfiguredSector() {
        store.setCardSector(4);
        WriteCardSectorPasswordConfigRespVO config = service.getUnifiedConfig(7L);
        assertEquals(7L, config.getStoreId().longValue());
        assertEquals(4, config.getCardSector().intValue());
        assertEquals(store.getCardSectorPwd(), config.getCardSectorPwd());
        assertThrows(ServiceException.class, () -> service.getUnifiedConfig(8L));
        verify(stores, never()).selectById(8L);
    }

    @Test void staleStoreFormsCannotRevertUpdatedKey() {
        StoreServiceImpl storeService = storeService();
        StoreCardConfigSaveReqVO config = new StoreCardConfigSaveReqVO(); config.setStoreId(7L);
        config.setCardSectorPwd("FFFFFFFFFFFF"); config.setExpectedCardSectorPwd("FFFFFFFFFFFF");
        assertThrows(ServiceException.class, () -> storeService.updateStoreCardConfig(config));
        StoreSaveReqVO form = new StoreSaveReqVO(); form.setId(7L); form.setBrandId(1); form.setName("test");
        form.setCardSectorPwd("FFFFFFFFFFFF"); form.setExpectedCardSectorPwd("FFFFFFFFFFFF");
        assertThrows(ServiceException.class, () -> storeService.updateStore(form));
        verify(stores, never()).updateById(any(StoreDO.class));
    }

    private StoreServiceImpl storeService() {
        StoreServiceImpl result = spy(new StoreServiceImpl());
        ReflectionTestUtils.setField(result, "storeMapper", stores);
        ReflectionTestUtils.setField(result, "cardSectorPasswordService", service);
        DeptService departments = mock(DeptService.class);
        DeptDO department = new DeptDO(); department.setId(18L);
        store.setDeptId(18L);
        when(departments.getDept(18L)).thenReturn(department);
        ReflectionTestUtils.setField(result, "deptService", departments);
        doNothing().when(result).validateCurrentUserCanAccessStore(7L);
        BrandMapper brands = mock(BrandMapper.class); BrandDO brand = new BrandDO(); brand.setId(1); brand.setStatus(0);
        when(brands.selectById(1)).thenReturn(brand); ReflectionTestUtils.setField(result, "brandMapper", brands);
        PermissionService roles = mock(PermissionService.class);
        when(roles.hasAnyRoles(42L, "super_admin", "platform_admin", "platform_staff")).thenReturn(true);
        ReflectionTestUtils.setField(result, "permissionService", roles);
        return result;
    }

    private static CardSectorPasswordLogDO history(String target, String original) {
        CardSectorPasswordLogDO row = new CardSectorPasswordLogDO();
        row.setNewPassword(target); row.setOldPassword(original); return row;
    }
    private static String withUsbChecksum(String body) {
        int checksum = 0;
        for (int i = 0; i < body.length(); i += 2) checksum = (checksum + Integer.parseInt(body.substring(i, i + 2), 16)) & 0xFF;
        return body + String.format("%02X", checksum);
    }

    private WriteCardSectorPasswordReqVO configChange(String expected, String target) {
        WriteCardSectorPasswordReqVO req = new WriteCardSectorPasswordReqVO(); req.setStoreId(7L);
        req.setExpectedCardSectorPwd(expected); req.setCardSectorPwd(target); return req;
    }
    private WriteCardPasswordPrepareReqVO prepareRequest() {
        WriteCardPasswordPrepareReqVO req = new WriteCardPasswordPrepareReqVO(); req.setStoreId(7L); req.setId(9L);
        req.setOldPassword("FFFFFFFFFFFF"); req.setCardNumber("AABBCCDDEEFF"); return req;
    }
    private WriteCardPasswordResultReqVO resultRequest(String result) {
        WriteCardPasswordResultReqVO req = new WriteCardPasswordResultReqVO(); req.setStoreId(7L);
        req.setOperationId(prepared.getOperationId()); req.setDriverCrcVerified(true); req.setNewPasswordReadVerified(true);
        req.setVerifiedCardUid(prepared.getCardNumber()); req.setVerifiedSector(prepared.getSector());
        req.setResponseHex(withUsbChecksum("B3A203" + result + prepared.getCommandId() + prepared.getCardNumber()
                + String.format("%02X", prepared.getSector()) + "00".repeat(48)));
        return req;
    }
}
