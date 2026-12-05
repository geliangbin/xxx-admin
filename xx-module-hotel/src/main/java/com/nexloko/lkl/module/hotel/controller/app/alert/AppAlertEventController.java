package com.nexloko.lkl.module.hotel.controller.app.alert;

import com.nexloko.lkl.framework.common.pojo.CommonResult;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.module.hotel.controller.admin.alert.vo.AlertEventHandleReqVO;
import com.nexloko.lkl.module.hotel.controller.app.alert.vo.*;
import com.nexloko.lkl.module.hotel.dal.mongo.log.LogMongoRepository;
import com.nexloko.lkl.module.hotel.service.alert.AlertEventService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.validation.annotation.Validated;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import javax.annotation.Resource;
import javax.validation.Valid;

import java.util.List;

import static com.nexloko.lkl.framework.common.pojo.CommonResult.success;

@Tag(name = "B端 - 飞房/异常告警事件")
@RestController
@RequestMapping("/hotel/alert-event")
@Validated
public class AppAlertEventController {

    @Resource
    private AlertEventService alertEventService;
    @Resource
    private LogMongoRepository logMongoRepository;

    @PreAuthorize("@ss.hasPermission('hotel:alert-event:handle')")
    @PutMapping("/handle")
    @Operation(summary = "处理/忽略告警事件")
    public CommonResult<Boolean> handleEvent(@Valid @RequestBody AlertEventHandleReqVO reqVO) {
        alertEventService.handleEvent(reqVO);
        return success(true);
    }

    @PreAuthorize("@ss.hasPermission('hotel:alert-event:query')")
    @GetMapping("/summary")
    @Operation(summary = "获取告警事件汇总（按事件类型分组）")
    public CommonResult<List<AppAlertEventSummaryRespVO>> getEventSummary(@Valid AppAlertEventSummaryReqVO reqVO) {
        List<AppAlertEventSummaryRespVO> summaryList = alertEventService.getEventSummary(reqVO.getStoreId());
        return success(summaryList);
    }

    @PreAuthorize("@ss.hasPermission('hotel:alert-event:query')")
    @GetMapping("/detail-page")
    @Operation(summary = "获取告警事件详情分页列表")
    public CommonResult<PageResult<AppAlertEventDetailRespVO>> getEventDetailPage(@Valid AppAlertEventDetailReqVO reqVO) {
        PageResult<AppAlertEventDetailRespVO> pageResult = alertEventService.getEventDetailPage(reqVO);
        return success(pageResult);
    }


    @PreAuthorize("@ss.hasPermission('hotel:alert-event:query')")
    @GetMapping("/stats")
    @Operation(summary = "获取飞房预警统计（柱状图+类型明细）")
    public CommonResult<AppAlertEventStatsRespVO> getEventStats(
            @RequestParam("storeId") Long storeId) {
        return success(alertEventService.getEventStats(storeId));
    }
}