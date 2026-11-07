package com.nexloko.lkl.module.erp.controller.admin.finance.payment;

import com.nexloko.lkl.framework.common.pojo.CommonResult;
import com.nexloko.lkl.framework.common.pojo.PageParam;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.excel.core.util.AttachmentExcelUtils;
import com.nexloko.lkl.framework.excel.core.util.ExcelUtils;
import com.nexloko.lkl.module.erp.controller.admin.finance.payment.vo.ErpFinancePaymentPageReqVO;
import com.nexloko.lkl.module.erp.controller.admin.finance.payment.vo.ErpFinancePaymentRespVO;
import com.nexloko.lkl.module.erp.controller.admin.finance.payment.vo.ErpFinancePaymentSaveReqVO;
import com.nexloko.lkl.module.erp.convert.finance.payment.ErpFinancePaymentConvert;
import com.nexloko.lkl.module.erp.dal.dataobject.finance.payment.ErpFinancePaymentDO;
import com.nexloko.lkl.module.erp.service.finance.payment.ErpFinancePaymentService;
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

@Tag(name = "管理后台 - ERP 付款单")
@RestController
@RequestMapping("/erp/finance-payment")
@Validated
public class ErpFinancePaymentController {

    @Resource
    private ErpFinancePaymentService financePaymentService;

    @PostMapping("/create")
    @Operation(summary = "创建付款单")
    @PreAuthorize("@ss.hasPermission('erp:finance-payment:create')")
    public CommonResult<Long> createFinancePayment(@Valid @RequestBody ErpFinancePaymentSaveReqVO createReqVO) {
        return success(financePaymentService.createFinancePayment(createReqVO));
    }

    @PutMapping("/update")
    @Operation(summary = "更新付款单")
    @PreAuthorize("@ss.hasPermission('erp:finance-payment:update')")
    public CommonResult<Boolean> updateFinancePayment(@Valid @RequestBody ErpFinancePaymentSaveReqVO updateReqVO) {
        financePaymentService.updateFinancePayment(updateReqVO);
        return success(true);
    }

    @DeleteMapping("/delete")
    @Operation(summary = "删除付款单")
    @Parameter(name = "id", description = "编号", required = true)
    @PreAuthorize("@ss.hasPermission('erp:finance-payment:delete')")
    public CommonResult<Boolean> deleteFinancePayment(@RequestParam("id") Long id) {
        financePaymentService.deleteFinancePayment(id);
        return success(true);
    }

    @PutMapping("/audit")
    @Operation(summary = "审核付款单")
    @Parameter(name = "id", description = "编号", required = true)
    @PreAuthorize("@ss.hasPermission('erp:finance-payment:update')")
    public CommonResult<Boolean> auditFinancePayment(@RequestParam("id") Long id) {
        financePaymentService.auditFinancePayment(id);
        return success(true);
    }

    @GetMapping("/get")
    @Operation(summary = "获得付款单")
    @Parameter(name = "id", description = "编号", required = true, example = "1024")
    @PreAuthorize("@ss.hasPermission('erp:finance-payment:query')")
    public CommonResult<ErpFinancePaymentRespVO> getFinancePayment(@RequestParam("id") Long id) {
        return success(financePaymentService.getFinancePaymentDetail(id));
    }

    @GetMapping("/page")
    @Operation(summary = "获得付款单分页")
    @PreAuthorize("@ss.hasPermission('erp:finance-payment:query')")
    public CommonResult<PageResult<ErpFinancePaymentRespVO>> getFinancePaymentPage(
            @Valid ErpFinancePaymentPageReqVO pageReqVO) {
        return success(financePaymentService.getFinancePaymentDetailPage(pageReqVO));
    }

    @GetMapping("/list-all-simple")
    @Operation(summary = "获取付款单精简信息列表")
    public CommonResult<List<ErpFinancePaymentRespVO>> getSimpleFinancePaymentList() {
        List<ErpFinancePaymentDO> list = financePaymentService.getFinancePaymentList();
        return success(ErpFinancePaymentConvert.INSTANCE.convertList(list));
    }

    @GetMapping("/export-excel")
    @Operation(summary = "导出付款单 Excel")
    @PreAuthorize("@ss.hasPermission('erp:finance-payment:export')")
    public void exportFinancePaymentExcel(@Valid ErpFinancePaymentPageReqVO pageReqVO,
            HttpServletResponse response) throws IOException {
        pageReqVO.setPageSize(PageParam.PAGE_SIZE_NONE);
        List<ErpFinancePaymentRespVO> voList = financePaymentService.getFinancePaymentDetailPage(pageReqVO).getList();
        for (ErpFinancePaymentRespVO vo : voList) {
            List<String> images = AttachmentExcelUtils.filterImages(vo.getAttachments());
            List<String> files = AttachmentExcelUtils.filterFiles(vo.getAttachments());
            vo.setAttachmentImages(images != null ? String.join("\n", images) : null);
            vo.setAttachmentFiles(files != null ? String.join("\n", files) : null);
        }
        ExcelUtils.write(response, "付款单数据.xls", "数据", ErpFinancePaymentRespVO.class, voList);
    }

}