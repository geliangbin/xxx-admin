package com.nexloko.lkl.module.hotel.controller.admin.liveorder;

import io.swagger.v3.oas.annotations.Parameters;
import org.springframework.web.bind.annotation.*;
import javax.annotation.Resource;
import org.springframework.validation.annotation.Validated;
import org.springframework.security.access.prepost.PreAuthorize;
import io.swagger.v3.oas.annotations.tags.Tag;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.Operation;

import javax.validation.constraints.*;
import javax.validation.*;
import javax.servlet.http.*;
import java.util.*;
import java.io.IOException;

import com.nexloko.lkl.framework.common.pojo.PageParam;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.common.pojo.CommonResult;
import com.nexloko.lkl.framework.common.util.object.BeanUtils;
import static com.nexloko.lkl.framework.common.pojo.CommonResult.success;

import com.nexloko.lkl.framework.excel.core.util.ExcelUtils;

import com.nexloko.lkl.framework.apilog.core.annotation.ApiAccessLog;
import static com.nexloko.lkl.framework.apilog.core.enums.OperateTypeEnum.*;

import com.nexloko.lkl.module.hotel.controller.admin.liveorder.vo.*;
import com.nexloko.lkl.module.hotel.dal.dataobject.liveorder.LiveOrderDO;
import com.nexloko.lkl.module.hotel.service.liveorder.LiveOrderService;

@Tag(name = "管理后台 - 入住单")
@RestController
@RequestMapping("/hotel/live-order")
@Validated
public class LiveOrderController {

    @Resource
    private LiveOrderService liveOrderService;


    @PostMapping("/changeRoom")
    @Operation(summary = "换房")
    public CommonResult<Long> changeRoom(@Valid @RequestBody LiveOrderChangeRoomReqVO reqVO) {
        return success(liveOrderService.changeRoom(reqVO));
    }

    @PutMapping("/checkOutGuest/{guestId}")
    @Operation(summary = "客人离店")
    @Parameter(name = "guestId", description = "客人ID", required = true, example = "1")
    //@PreAuthorize("@ss.hasPermission('hotel:live-order:update')")
    public CommonResult<Boolean> checkOutGuest(@PathVariable("guestId") Long guestId,
                                               @RequestParam("storeId") Long storeId) {
        liveOrderService.checkOutGuest(guestId, storeId);
        return success(true);
    }


    @PostMapping("/create")
    @Operation(summary = "创建入住单")
    //@PreAuthorize("@ss.hasPermission('hotel:live-order:create')")
    public CommonResult<Long> createLiveOrder(@Valid @RequestBody LiveOrderSaveReqVO createReqVO) {
        return success(liveOrderService.createLiveOrder(createReqVO));
    }

    @PostMapping("/add/guest")
   @Operation(summary = "新增入住人")
    //@PreAuthorize("@ss.hasPermission('hotel:live-order:update')")
    public CommonResult<Long> addGuest(@Valid @RequestBody LiveOrderGuestAddReqVO reqVO) {
        return success(liveOrderService.addGuest(reqVO));
    }

    @PutMapping("/update")
    @Operation(summary = "更新入住单")
  //  @PreAuthorize("@ss.hasPermission('hotel:live-order:update')")
    public CommonResult<Boolean> updateLiveOrder(@Valid @RequestBody LiveOrderSaveReqVO updateReqVO) {
        liveOrderService.updateLiveOrder(updateReqVO);
        return success(true);
    }

    @DeleteMapping("/delete")
    @Operation(summary = "删除入住单")
    @Parameter(name = "id", description = "编号", required = true)
  //  @PreAuthorize("@ss.hasPermission('hotel:live-order:delete')")
    public CommonResult<Boolean> deleteLiveOrder(@RequestParam("id") Long id) {
        liveOrderService.deleteLiveOrder(id);
        return success(true);
    }

    @DeleteMapping("/delete-list")
    @Parameter(name = "ids", description = "编号", required = true)
    @Operation(summary = "批量删除入住单")
              //  @PreAuthorize("@ss.hasPermission('hotel:live-order:delete')")
    public CommonResult<Boolean> deleteLiveOrderList(@RequestParam("ids") List<Long> ids) {
        liveOrderService.deleteLiveOrderListByIds(ids);
        return success(true);
    }

    @GetMapping("/get")
    @Operation(summary = "获得入住单")
    @Parameter(name = "id", description = "编号", required = true, example = "1024")
    public CommonResult<LiveOrderRespVO> getLiveOrder(@RequestParam("id") Long id) {
        LiveOrderDO liveOrder = liveOrderService.getLiveOrder(id);
        return success(BeanUtils.toBean(liveOrder, LiveOrderRespVO.class));
    }

    @GetMapping("/page")
    @Operation(summary = "获得入住单分页")
    public CommonResult<PageResult<LiveOrderRespVO>> getLiveOrderPage(@Valid LiveOrderPageReqVO pageReqVO) {
        PageResult<LiveOrderDO> pageResult = liveOrderService.getLiveOrderPage(pageReqVO);
        return success(BeanUtils.toBean(pageResult, LiveOrderRespVO.class));
    }



    @GetMapping("/export-excel")
    @Operation(summary = "导出入住单 Excel")
    //@PreAuthorize("@ss.hasPermission('hotel:live-order:export')")
    @ApiAccessLog(operateType = EXPORT)
    public void exportLiveOrderExcel(@Valid LiveOrderPageReqVO pageReqVO,
              HttpServletResponse response) throws IOException {
        pageReqVO.setPageSize(PageParam.PAGE_SIZE_NONE);
        List<LiveOrderDO> list = liveOrderService.getLiveOrderPage(pageReqVO).getList();
        // 导出 Excel
        ExcelUtils.write(response, "入住单.xls", "数据", LiveOrderRespVO.class,
                        BeanUtils.toBean(list, LiveOrderRespVO.class));
    }

    @GetMapping("/getDetailInfo/{id}")
    @Operation(summary = "获取入住单详细信息")
   //@PreAuthorize("@ss.hasPermission('hotel:live-order:query')")
    public CommonResult<LiveOrderDetailVO> getDetailInfo(@PathVariable("id") Long id,
                                                         @RequestParam("storeId") Long storeId) {
        LiveOrderDetailVO detailVO = liveOrderService.getDetailInfo(id, storeId);
        return success(detailVO);
    }


    /**
     * 根据入住单ID查询房间详情、写卡记录、日志记录
     *
     * @param id 入住单ID
     * @param storeId 当前门店ID
     * @return 房间详情
     */
    @GetMapping("/room/detail/{id}")
    @Operation(summary = "根据入住单ID查询房间详情、写卡记录、日志记录")
    @Parameters({
            @Parameter(name = "id", description = "入住单ID", required = true),
            @Parameter(name = "storeId", description = "当前门店ID", required = true)
    })
    public CommonResult<RoomDetailRespVO> getRoomDetail(@PathVariable("id") Long id,
                                                        @RequestParam("storeId") Long storeId) {
        return success(liveOrderService.getRoomDetailByLiveOrderId(id, storeId));
    }


    /**
     * 根据入住单ID分页查询房间门锁日志
     *
     * @param id 入住单ID
     * @param reqVO 查询条件
     * @return 门锁日志分页
     */
    @GetMapping("/room/lock-log/page/{id}")
    @Operation(summary = "根据入住单ID分页查询房间门锁日志")
    @Parameters({
            @Parameter(name = "id", description = "入住单ID", required = true),
            @Parameter(name = "storeId", description = "当前门店ID", required = true)
    })
    public CommonResult<PageResult<RoomLockLogPageRespVO>> getRoomLockLogPage(@PathVariable("id") Long id,
                                                                              @Valid RoomLockLogPageReqVO reqVO) {
        return success(liveOrderService.getRoomLockLogPage(id, reqVO));
    }


    /**
     * 根据入住单ID执行退房
     *
     * @param orderId 入住单ID
     * @param storeId 当前门店ID
     * @return 退房结果
     */
    @PutMapping("/checkOut/{orderId}")
    @Operation(summary = "根据入住单ID执行退房")
    @Parameters({
            @Parameter(name = "orderId", description = "入住单ID", required = true),
            @Parameter(name = "storeId", description = "当前门店ID", required = true)
    })
   // @PreAuthorize("@ss.hasPermission('hotel:live-order:check-out')")
    public CommonResult<String> checkOut(@PathVariable("orderId") Long orderId,
                                         @RequestParam("storeId") Long storeId,
                                         @RequestParam(value = "autoCheckout", required = false, defaultValue = "false") Boolean autoCheckout) {
        if (Boolean.TRUE.equals(autoCheckout)) {
            liveOrderService.autoCheckOut(orderId, storeId);
            return success("自动退房成功");
        }
        liveOrderService.checkOut(orderId, storeId);
        return success("退房成功");
    }


    /**
     * 续住
     *
     * 这里为了兼容你原来的前端调用地址，同时支持：
     * /continue-stay
     * /continueStay
     */
    @PostMapping(value = {"/continue-stay", "/continueStay"})
    @Operation(summary = "续住")
   // @PreAuthorize("@ss.hasPermission('hotel:live-order:update')")
    public CommonResult<Boolean> continueStay(@Valid @RequestBody LiveOrderContinueStayReqVO reqVO) {
        liveOrderService.continueStay(reqVO);
        return success(Boolean.TRUE);
    }
}