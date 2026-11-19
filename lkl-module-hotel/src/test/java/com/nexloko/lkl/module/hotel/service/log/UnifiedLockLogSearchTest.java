package com.nexloko.lkl.module.hotel.service.log;

import com.nexloko.lkl.module.hotel.controller.admin.log.vo.UnifiedLockLogPageReqVO;
import com.nexloko.lkl.module.hotel.dal.mongo.log.UnifiedLockLogRepository;
import com.nexloko.lkl.module.hotel.service.userstore.UserStoreService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class UnifiedLockLogSearchTest {
    private UnifiedLockLogService service;
    private UserStoreService stores;
    private UnifiedLockLogRepository repository;

    @BeforeEach
    void start() {
        service = new UnifiedLockLogService(); stores = mock(UserStoreService.class); repository = mock(UnifiedLockLogRepository.class);
        LockLogTenantPolicy policy = mock(LockLogTenantPolicy.class);
        when(policy.queryTenantId()).thenReturn(1L); when(stores.hasStorePermission(7L)).thenReturn(true);
        when(repository.count(any(), any(), any(), any())).thenReturn(42L);
        ReflectionTestUtils.setField(service, "userStoreService", stores);
        ReflectionTestUtils.setField(service, "tenantPolicy", policy);
        ReflectionTestUtils.setField(service, "repository", repository);
    }

    @Test
    void defaultAndClearedRangeUseBeijingTodayMinusTenThroughEndOfToday() {
        LocalDate today = LocalDate.now(ZoneId.of("Asia/Shanghai"));
        for (LocalDateTime[] input : new LocalDateTime[][]{null, new LocalDateTime[0], new LocalDateTime[]{null,null}}) {
            UnifiedLockLogPageReqVO req = new UnifiedLockLogPageReqVO(); req.setStoreId(7L); req.setCreateTime(input);
            assertEquals(42L, service.count(req));
            assertArrayEquals(new LocalDateTime[]{today.minusDays(10).atStartOfDay(),today.plusDays(1).atStartOfDay().minusSeconds(1)},req.getCreateTime());
        }
    }

    @Test
    void explicitRangeAndStoreAuthorizationAreSharedByCountEndpoint() {
        UnifiedLockLogPageReqVO req = new UnifiedLockLogPageReqVO(); req.setStoreId(7L);
        LocalDateTime[] range = {LocalDateTime.parse("2026-11-01T00:00:00"), LocalDateTime.parse("2026-11-02T23:59:59")};
        req.setCreateTime(range); service.count(req); assertArrayEquals(range,req.getCreateTime());
        verify(repository).count(eq(req),eq(1L),eq(List.of(7L)),isNull());
        when(stores.hasStorePermission(7L)).thenReturn(false);
        assertThrows(RuntimeException.class,()->service.count(req));
        verifyNoMoreInteractions(repository);
    }

    @Test
    void reversedRangeIsRejectedBeforeReadingDatabase() {
        UnifiedLockLogPageReqVO req = new UnifiedLockLogPageReqVO(); req.setStoreId(7L);
        req.setCreateTime(new LocalDateTime[]{LocalDateTime.parse("2026-11-20T00:00:00"),LocalDateTime.parse("2026-11-19T23:59:59")});
        assertThrows(RuntimeException.class,()->service.count(req)); verifyNoInteractions(repository);
    }

    @Test
    void completeSequenceKeepsLeadingZerosEvenWhenOtherFieldsUseFuzzySearch() {
        UnifiedLockLogPageReqVO req = new UnifiedLockLogPageReqVO(); req.setStoreId(7L);
        req.setFuzzy(true); req.setMessageId(" 001321 ");
        service.count(req); assertEquals("001321", req.getMessageId());
        verify(repository).count(eq(req), eq(1L), eq(List.of(7L)), isNull());
    }

    @Test
    void shortSequenceIsPaddedOnlyInExactModeAndHexInputIsNormalized() {
        UnifiedLockLogPageReqVO exact = new UnifiedLockLogPageReqVO(); exact.setStoreId(7L);
        exact.setMessageId("0x13ab"); service.count(exact); assertEquals("0013AB", exact.getMessageId());
        UnifiedLockLogPageReqVO partial = new UnifiedLockLogPageReqVO(); partial.setStoreId(7L);
        partial.setFuzzy(true); partial.setMessageId("13ab"); service.count(partial); assertEquals("13AB", partial.getMessageId());
    }

    @Test
    void invalidSequenceIsRejectedBeforeAnyDatabaseQuery() {
        for (String value : List.of("0013210", "12G321", "13-21")) {
            UnifiedLockLogPageReqVO req = new UnifiedLockLogPageReqVO(); req.setStoreId(7L); req.setMessageId(value);
            assertThrows(RuntimeException.class, () -> service.count(req));
        }
        verifyNoInteractions(repository);
    }
}
