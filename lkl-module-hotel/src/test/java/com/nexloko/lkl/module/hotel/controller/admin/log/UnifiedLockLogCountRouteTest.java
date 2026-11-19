package com.nexloko.lkl.module.hotel.controller.admin.log;

import com.nexloko.lkl.framework.common.pojo.CommonResult;
import com.nexloko.lkl.framework.common.pojo.PageParam;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.web.config.LklWebAutoConfiguration;
import com.nexloko.lkl.framework.web.config.WebProperties;
import com.nexloko.lkl.module.hotel.controller.admin.log.vo.UnifiedLockLogPageReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.log.vo.UnifiedLockLogRespVO;
import com.nexloko.lkl.module.hotel.service.log.UnifiedLockLogService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import javax.validation.Valid;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class UnifiedLockLogCountRouteTest {
    private UnifiedLockLogService service;
    private MockMvc mvc;

    @BeforeEach
    void start() {
        service = mock(UnifiedLockLogService.class);
        when(service.count(any())).thenReturn(124L);
        UnifiedLockLogController controller = new UnifiedLockLogController();
        ReflectionTestUtils.setField(controller, "lockLogs", service);
        // Use the project's real admin-api prefix rules, not a hard-coded mock route.
        mvc = MockMvcBuilders.standaloneSetup(controller)
                .setCustomHandlerMapping(() -> new LklWebAutoConfiguration()
                        .webMvcRegistrations(new WebProperties()).getRequestMappingHandlerMapping())
                .build();
    }

    @Test
    void establishedPageRouteReturnsCountWithoutRenderingAnotherPage() throws Exception {
        mvc.perform(get("/admin-api/lock/log/unified-page")
                        .param("storeId", "47").param("logKind", "EXCHANGE")
                        .param("room", "801").param("deviceMac", "CDC4D63D55E0")
                        .param("sourceClient", "C").param("pairStatus", "PAIRED")
                        .param("createTime", "2026-11-09 00:00:00", "2026-11-19 23:59:59")
                        .param("pageNo", "1").param("pageSize", "1").param("countOnly", "true"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.total").value(124))
                .andExpect(jsonPath("$.data.list").isEmpty());
        ArgumentCaptor<UnifiedLockLogPageReqVO> args = ArgumentCaptor.forClass(UnifiedLockLogPageReqVO.class);
        verify(service).count(args.capture());
        assertEquals(47L, args.getValue().getStoreId());
        assertEquals("801", args.getValue().getRoom());
        assertEquals("CDC4D63D55E0", args.getValue().getDeviceMac());
        assertEquals("C", args.getValue().getSourceClient());
        assertEquals("PAIRED", args.getValue().getPairStatus());
        assertArrayEquals(new LocalDateTime[]{LocalDateTime.parse("2026-11-09T00:00:00"),LocalDateTime.parse("2026-11-19T23:59:59")},args.getValue().getCreateTime());
        verify(service, never()).page(any(), anyInt());
    }

    @Test
    void normalPageCallKeepsItsExistingResponse() throws Exception {
        UnifiedLockLogRespVO row = new UnifiedLockLogRespVO(); row.setId("row-1");
        when(service.page(any(), eq(0))).thenReturn(new PageResult<>(List.of(row), 124L));
        mvc.perform(get("/admin-api/lock/log/unified-page").param("storeId", "47"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.total").value(124))
                .andExpect(jsonPath("$.data.list[0].id").value("row-1"));
        verify(service).page(any(), eq(0)); verify(service, never()).count(any());
    }

    @Test
    void explicitFalseAlsoKeepsNormalPaging() throws Exception {
        when(service.page(any(), eq(0))).thenReturn(new PageResult<>(List.of(), 0L));
        mvc.perform(get("/admin-api/lock/log/unified-page").param("countOnly", "false"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.total").value(0));
        verify(service).page(any(), eq(0)); verify(service, never()).count(any());
    }

    @Test
    void standaloneCountRouteRemainsAvailableToExistingClients() throws Exception {
        mvc.perform(get("/admin-api/lock/log/unified-count").param("storeId", "47"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data").value(124));
        verify(service).count(any());
    }

    @Test
    void invalidPageSizeIsRejectedBeforeAnyQuery() throws Exception {
        mvc.perform(get("/admin-api/lock/log/unified-page").param("countOnly", "true").param("pageSize", "0"))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(service);
    }

    @Test
    void pageRouteRetainsTheSameQueryPermission() throws Exception {
        String page = UnifiedLockLogController.class.getMethod("page", UnifiedLockLogPageReqVO.class)
                .getAnnotation(PreAuthorize.class).value();
        String count = UnifiedLockLogController.class.getMethod("count", UnifiedLockLogPageReqVO.class)
                .getAnnotation(PreAuthorize.class).value();
        assertEquals("@ss.hasPermission('lock:log:query')", page);
        assertEquals(page, count);
    }

    @Test
    void previousBackendIgnoresNewFlagAndStillReturnsAnExactTotal() throws Exception {
        MockMvc legacy = MockMvcBuilders.standaloneSetup(new LegacyPageController()).build();
        legacy.perform(get("/admin-api/lock/log/unified-page").param("storeId", "47")
                        .param("pageNo", "1").param("pageSize", "1").param("countOnly", "true"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.total").value(124))
                .andExpect(jsonPath("$.data.list[0]").value("legacy-row"));
    }

    @RestController
    static class LegacyPageController {
        @GetMapping("/admin-api/lock/log/unified-page")
        public CommonResult<PageResult<String>> page(@Valid LegacyPageRequest request) {
            assertEquals(1, request.getPageSize());
            return CommonResult.success(new PageResult<>(List.of("legacy-row"), 124L));
        }
    }

    // The previous request DTO deliberately has no countOnly field.
    static class LegacyPageRequest extends PageParam { }
}
