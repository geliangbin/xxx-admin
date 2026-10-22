package com.nexloko.lkl.module.hotel.service.dashboard;

import com.nexloko.lkl.module.hotel.controller.admin.dashboard.vo.DashboardOverviewRespVO;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** 首页待办调整：疑似飞房在右侧独立展示，待写卡确认不在首页展示。 */
class DashboardHomepagePendingTaskTest {

    private DashboardOverviewRespVO tasksFor(long alerts, long flies, long cards) throws Exception {
        DashboardOverviewRespVO overview = new DashboardOverviewRespVO();
        overview.getTodaySummary().setPendingAlertCount(alerts);
        overview.getTodaySummary().setFlyRoomAlertCount(flies);
        overview.getTodaySummary().setPendingWriteCardCount(cards);
        Method method = DashboardServiceImpl.class.getDeclaredMethod(
                "fillPendingTasks", DashboardOverviewRespVO.class, java.util.Map.class);
        method.setAccessible(true);
        method.invoke(new DashboardServiceImpl(), overview, new HashMap<String, String>());
        return overview;
    }

    @Test
    void onlyOtherAlertIsListedWhenFlyAndCardArePresent() throws Exception {
        DashboardOverviewRespVO overview = tasksFor(5L, 3L, 7L);
        Set<String> types = overview.getPendingTasks().stream()
                .map(DashboardOverviewRespVO.PendingTaskVO::getType).collect(Collectors.toSet());
        assertTrue(types.contains("ALERT"));
        assertFalse(types.contains("FLY"));
        assertFalse(types.contains("CARD"));
        assertEquals("待处理异常告警", overview.getPendingTasks().get(0).getTitle());
        assertEquals(5L, overview.getPendingTasks().get(0).getCount().longValue());
    }

    @Test
    void noHomepageActionWhenOnlyFlyAndCardRemain() throws Exception {
        DashboardOverviewRespVO overview = tasksFor(0L, 3L, 7L);
        assertEquals(1, overview.getPendingTasks().size());
        assertEquals("OK", overview.getPendingTasks().get(0).getType());
    }
}
