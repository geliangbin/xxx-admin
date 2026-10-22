package com.nexloko.lkl.module.hotel.service.dashboard;

import com.nexloko.lkl.module.hotel.controller.admin.dashboard.vo.DashboardOverviewRespVO;
import com.nexloko.lkl.module.hotel.controller.admin.dashboard.vo.DashboardDetailsRespVO;
import java.time.LocalDateTime;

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



    /** 轻量工单分类统计接口，复用首页同一业务口径。 */
    java.util.List<DashboardOverviewRespVO.WorkOrderTypeCountVO> getWorkOrderStats(Long storeId);

    DashboardDetailsRespVO getDetails(Long storeId, String type, Integer pageNo, Integer pageSize, String keyword);
    /** 单门店聊天消息台账高级查询，不与首页汇总查询条件混用。 */
    DashboardDetailsRespVO getChatMessagePage(Long storeId, Integer pageNo, Integer pageSize,
            String keyword, Integer status, String source, String orderCode, String roomNo,
            Long recordId, LocalDateTime beginTime, LocalDateTime endTime, Integer senderType);
}
