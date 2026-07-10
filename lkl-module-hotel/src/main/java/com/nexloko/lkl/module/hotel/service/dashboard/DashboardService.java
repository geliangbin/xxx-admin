package com.nexloko.lkl.module.hotel.service.dashboard;

import com.nexloko.lkl.module.hotel.controller.admin.dashboard.vo.DashboardOverviewRespVO;

/**
 * 酒店首页驾驶舱 Service。
 */
public interface DashboardService {

    /**
     * 查询当前门店首页运营总览。
     *
     * @param storeId 当前门店 ID
     * @return 首页总览
     */
    DashboardOverviewRespVO getOverview(Long storeId);
}
