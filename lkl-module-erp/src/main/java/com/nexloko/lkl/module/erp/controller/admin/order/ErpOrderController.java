package com.nexloko.lkl.module.erp.controller.admin.order;

import com.nexloko.lkl.framework.common.pojo.CommonResult;
import com.nexloko.lkl.framework.common.pojo.PageParam;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.excel.core.util.AttachmentExcelUtils;
import com.nexloko.lkl.framework.excel.core.util.ExcelUtils;
import com.nexloko.lkl.module.erp.controller.admin.order.vo.ErpOrderPageReqVO;
import com.nexloko.lkl.module.erp.controller.admin.order.vo.ErpOrderRespVO;
import com.nexloko.lkl.module.erp.controller.admin.order.vo.ErpOrderSaveReqVO;
import com.nexloko.lkl.module.erp.convert.order.ErpOrderConvert;
import com.nexloko.lkl.module.erp.dal.dataobject.order.ErpOrderDO;
import com.nexloko.lkl.module.erp.service.order.ErpOrderService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import javax.annotation.Resource;
import javax.servlet.http.HttpServletResponse;
import javax.validation.Valid;
import java.io.IOException;
import java.util.List;

import static com.nexloko.lkl.framework.common.pojo.CommonResult.success;

@Tag(name = "管理后台 - ERP 订单")
@RestController
@RequestMapping("/erp/order")
@Validated
public class ErpOrderController {

    @Resource
    private ErpOrderService orderService;

    @PostMapping("/create")
    @Operation(summary = "创建订单")
    @PreAuthorize("@ss.hasPermission('erp:order:create')")
    public CommonResult<Long> createOrder(@Valid @RequestBody ErpOrderSaveReqVO createReqVO) {
        return success(orderService.createOrder(createReqVO));
    }

    @PutMapping("/update")
    @Operation(summary = "更新订单")
    @PreAuthorize("@ss.hasPermission('erp:order:update')")
    public CommonResult<Boolean> updateOrder(@Valid @RequestBody ErpOrderSaveReqVO updateReqVO) {
        orderService.updateOrder(updateReqVO);
        return success(true);
    }

    @DeleteMapping("/delete")
    @Operation(summary = "删除订单")
    @Parameter(name = "id", description = "编号", required = true)
    @PreAuthorize("@ss.hasPermission('erp:order:delete')")
    public CommonResult<Boolean> deleteOrder(@RequestParam("id") Long id) {
        orderService.deleteOrder(id);
        return success(true);
    }

    @PutMapping("/cancel")
    @Operation(summary = "取消订单")
    @Parameter(name = "id", description = "编号", required = true)
    @PreAuthorize("@ss.hasPermission('erp:order:update')")
    public CommonResult<Boolean> cancelOrder(@RequestParam("id") Long id) {
        orderService.cancelOrder(id);
        return success(true);
    }

    @PutMapping("/confirm")
    @Operation(summary = "确认订单（待确认 -> 已确认）")
    @Parameter(name = "id", description = "编号", required = true)
    @PreAuthorize("@ss.hasPermission('erp:order:update')")
    public CommonResult<Boolean> confirmOrder(@RequestParam("id") Long id) {
        orderService.confirmOrder(id);
        return success(true);
    }

    @GetMapping("/get")
    @Operation(summary = "获得订单")
    @Parameter(name = "id", description = "编号", required = true, example = "1024")
    @PreAuthorize("@ss.hasPermission('erp:order:query')")
    public CommonResult<ErpOrderRespVO> getOrder(@RequestParam("id") Long id) {
        ErpOrderDO order = orderService.getOrder(id);
        return success(ErpOrderConvert.INSTANCE.convert(order));
    }

    @GetMapping("/page")
    @Operation(summary = "获得订单分页")
    @PreAuthorize("@ss.hasPermission('erp:order:query')")
    public CommonResult<PageResult<ErpOrderRespVO>> getOrderPage(@Valid ErpOrderPageReqVO pageReqVO) {
        PageResult<ErpOrderDO> pageResult = orderService.getOrderPage(pageReqVO);
        return success(ErpOrderConvert.INSTANCE.convertPage(pageResult));
    }

    @GetMapping("/list-all-simple")
    @Operation(summary = "获取订单精简信息列表")
    public CommonResult<List<ErpOrderRespVO>> getSimpleOrderList() {
        List<ErpOrderDO> list = orderService.getOrderList();
        return success(ErpOrderConvert.INSTANCE.convertList(list));
    }

    @GetMapping("/export-excel")
    @Operation(summary = "导出订单 Excel")
    @PreAuthorize("@ss.hasPermission('erp:order:export')")
    public void exportOrderExcel(@Valid ErpOrderPageReqVO pageReqVO,
            HttpServletResponse response) throws IOException {
        pageReqVO.setPageSize(PageParam.PAGE_SIZE_NONE);
        List<ErpOrderDO> list = orderService.getOrderPage(pageReqVO).getList();
        List<ErpOrderRespVO> voList = ErpOrderConvert.INSTANCE.convertList(list);
        for (ErpOrderRespVO vo : voList) {
            List<String> images = AttachmentExcelUtils.filterImages(vo.getAttachments());
            List<String> files = AttachmentExcelUtils.filterFiles(vo.getAttachments());
            vo.setAttachmentImages(images != null ? String.join("\n", images) : null);
            vo.setAttachmentFiles(files != null ? String.join("\n", files) : null);
        }
        ExcelUtils.write(response, "订单数据.xls", "数据", ErpOrderRespVO.class, voList);
    }
}