package com.nexloko.lkl.module.hotel.service.dashboard;

import com.nexloko.lkl.module.hotel.controller.admin.dashboard.vo.DashboardOverviewRespVO;
import com.nexloko.lkl.module.hotel.dal.mysql.dashboard.DashboardWorkOrderStatsMapper;
import com.nexloko.lkl.module.hotel.service.userstore.UserStoreService;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/** 首页工单实体统计不合并消息记录；分类包含6个固定类型和其他/未分类。 */
class DashboardWorkOrderSplitTest {

    private DashboardServiceImpl serviceWith(DashboardWorkOrderStatsMapper statsMapper, List<Long> stores) {
        DashboardServiceImpl service = new DashboardServiceImpl();
        UserStoreService userStoreService = mock(UserStoreService.class);
        when(userStoreService.getLoginAuthorizedStoreIds()).thenReturn(stores);
        ReflectionTestUtils.setField(service, "dashboardWorkOrderStatsMapper", statsMapper);
        ReflectionTestUtils.setField(service, "userStoreService", userStoreService);
        return service;
    }

    private DashboardWorkOrderStatsMapper.PendingTypeCount row(Integer type, long count) {
        DashboardWorkOrderStatsMapper.PendingTypeCount row = new DashboardWorkOrderStatsMapper.PendingTypeCount();
        row.setType(type);
        row.setCnt(count);
        return row;
    }

    @Test
    void categoriesFillZerosAndCollectUnknownTypes() {
        DashboardWorkOrderStatsMapper mapper = mock(DashboardWorkOrderStatsMapper.class);
        when(mapper.selectPendingTypeCounts(eq(47L))).thenReturn(Arrays.asList(
                row(1, 2), row(2, 3), row(4, 4), row(5, 1), row(null, 1), row(9, 1)));
        DashboardServiceImpl service = serviceWith(mapper, Collections.singletonList(47L));
        List<DashboardOverviewRespVO.WorkOrderTypeCountVO> stats = service.getWorkOrderStats(47L);
        assertEquals(7, stats.size());
        assertEquals(0L, stats.get(2).getCount()); // 换房: 无待办也要出现0
        assertEquals(4L, stats.get(3).getCount()); // 送物
        assertEquals(0, stats.get(6).getType()); // 其他/未分类
        assertEquals(2L, stats.get(6).getCount());
        assertEquals(12L, stats.stream().mapToLong(DashboardOverviewRespVO.WorkOrderTypeCountVO::getCount).sum());
    }

    @Test
    void unauthorizedStoreCannotReadWorkOrderStats() {
        DashboardWorkOrderStatsMapper mapper = mock(DashboardWorkOrderStatsMapper.class);
        DashboardServiceImpl service = serviceWith(mapper, Collections.singletonList(47L));
        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> service.getWorkOrderStats(48L));
        assertEquals(HttpStatus.FORBIDDEN, ex.getStatus());
        verifyNoInteractions(mapper);
    }
}
