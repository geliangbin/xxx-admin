package com.nexloko.lkl.module.hotel.controller.admin.dashboard;

import com.nexloko.lkl.framework.common.pojo.CommonResult;
import com.nexloko.lkl.module.hotel.controller.admin.dashboard.vo.DashboardOverviewRespVO;
import com.nexloko.lkl.module.hotel.controller.admin.dashboard.vo.DashboardDetailsRespVO;
import com.nexloko.lkl.module.hotel.service.dashboard.DashboardService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import javax.annotation.Resource;

import static com.nexloko.lkl.framework.common.pojo.CommonResult.success;

/**
 * 酒店首页驾驶舱。
 *
 * <p>首页只做“运营总览 + 快速处理”，不要承载复杂管理动作；复杂动作跳转到房态、入住、设备、飞房、制卡等业务页面。</p>
 */
@Tag(name = "管理后台 - 酒店首页驾驶舱")
@RestController
@RequestMapping("/hotel/dashboard")
@Validated
public class DashboardController {

    @Resource
    private DashboardService dashboardService;

    @GetMapping("/overview")
    @Operation(summary = "获得当前门店首页驾驶舱总览")
    @Parameter(name = "storeId", description = "当前访问门店ID", required = true, example = "47")
    public CommonResult<DashboardOverviewRespVO> getOverview(@RequestParam("storeId") Long storeId) {
        return success(dashboardService.getOverview(storeId));
    }

    @GetMapping("/work-order-stats")
    @Operation(summary = "当前门店待处理工单分类数量（6类及其他）")
    public CommonResult<java.util.List<DashboardOverviewRespVO.WorkOrderTypeCountVO>> getWorkOrderStats(
            @RequestParam("storeId") Long storeId) {
        return success(dashboardService.getWorkOrderStats(storeId));
    }

    @GetMapping("/details")
    @Operation(summary = "首页指标/待办详情，返回真实数据分页")
    public CommonResult<DashboardDetailsRespVO> getDetails(
            @RequestParam("storeId") Long storeId,
            @RequestParam("type") String type,
            @RequestParam(value = "pageNo", defaultValue = "1") Integer pageNo,
            @RequestParam(value = "pageSize", defaultValue = "20") Integer pageSize,
            @RequestParam(value = "keyword", required = false) String keyword) {
        return success(dashboardService.getDetails(storeId, type, pageNo, pageSize, keyword));
    }
}
