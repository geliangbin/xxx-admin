package com.nexloko.lkl.module.hotel.controller.admin.orderguest;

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

import com.nexloko.lkl.module.hotel.controller.admin.orderguest.vo.*;
import com.nexloko.lkl.module.hotel.dal.dataobject.orderguest.OrderGuestDO;
import com.nexloko.lkl.module.hotel.service.orderguest.OrderGuestService;

@Tag(name = "管理后台 - 入住单-客人关联")
@RestController
@RequestMapping("/hotel/order-guest")
@Validated
public class OrderGuestController {

    @Resource
    private OrderGuestService orderGuestService;

    @PostMapping("/create")
    @Operation(summary = "创建入住单-客人关联")
    @PreAuthorize("@ss.hasPermission('hotel:order-guest:create')")
    public CommonResult<Long> createOrderGuest(@Valid @RequestBody OrderGuestSaveReqVO createReqVO) {
        return success(orderGuestService.createOrderGuest(createReqVO));
    }

    @PutMapping("/update")
    @Operation(summary = "更新入住单-客人关联")
    @PreAuthorize("@ss.hasPermission('hotel:order-guest:update')")
    public CommonResult<Boolean> updateOrderGuest(@Valid @RequestBody OrderGuestSaveReqVO updateReqVO) {
        orderGuestService.updateOrderGuest(updateReqVO);
        return success(true);
    }

    @DeleteMapping("/delete")
    @Operation(summary = "删除入住单-客人关联")
    @Parameter(name = "id", description = "编号", required = true)
    @PreAuthorize("@ss.hasPermission('hotel:order-guest:delete')")
    public CommonResult<Boolean> deleteOrderGuest(@RequestParam("id") Long id) {
        orderGuestService.deleteOrderGuest(id);
        return success(true);
    }

    @DeleteMapping("/delete-list")
    @Parameter(name = "ids", description = "编号", required = true)
    @Operation(summary = "批量删除入住单-客人关联")
                @PreAuthorize("@ss.hasPermission('hotel:order-guest:delete')")
    public CommonResult<Boolean> deleteOrderGuestList(@RequestParam("ids") List<Long> ids) {
        orderGuestService.deleteOrderGuestListByIds(ids);
        return success(true);
    }

    @GetMapping("/get")
    @Operation(summary = "获得入住单-客人关联")
    @Parameter(name = "id", description = "编号", required = true, example = "1024")
    @PreAuthorize("@ss.hasPermission('hotel:order-guest:query')")
    public CommonResult<OrderGuestRespVO> getOrderGuest(@RequestParam("id") Long id) {
        OrderGuestDO orderGuest = orderGuestService.getOrderGuest(id);
        return success(BeanUtils.toBean(orderGuest, OrderGuestRespVO.class));
    }

    @GetMapping("/page")
    @Operation(summary = "获得入住单-客人关联分页")
    @PreAuthorize("@ss.hasPermission('hotel:order-guest:query')")
    public CommonResult<PageResult<OrderGuestRespVO>> getOrderGuestPage(@Valid OrderGuestPageReqVO pageReqVO) {
        PageResult<OrderGuestDO> pageResult = orderGuestService.getOrderGuestPage(pageReqVO);
        return success(BeanUtils.toBean(pageResult, OrderGuestRespVO.class));
    }

    @GetMapping("/export-excel")
    @Operation(summary = "导出入住单-客人关联 Excel")
    @PreAuthorize("@ss.hasPermission('hotel:order-guest:export')")
    @ApiAccessLog(operateType = EXPORT)
    public void exportOrderGuestExcel(@Valid OrderGuestPageReqVO pageReqVO,
              HttpServletResponse response) throws IOException {
        pageReqVO.setPageSize(PageParam.PAGE_SIZE_NONE);
        List<OrderGuestDO> list = orderGuestService.getOrderGuestPage(pageReqVO).getList();
        // 导出 Excel
        ExcelUtils.write(response, "入住单-客人关联.xls", "数据", OrderGuestRespVO.class,
                        BeanUtils.toBean(list, OrderGuestRespVO.class));
    }

}