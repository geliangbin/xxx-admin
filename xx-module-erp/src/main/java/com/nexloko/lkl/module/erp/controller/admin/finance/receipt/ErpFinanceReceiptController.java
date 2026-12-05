package com.nexloko.lkl.module.erp.controller.admin.finance.receipt;

import com.nexloko.lkl.framework.common.pojo.CommonResult;
import com.nexloko.lkl.framework.common.pojo.PageParam;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.excel.core.util.AttachmentExcelUtils;
import com.nexloko.lkl.framework.excel.core.util.ExcelUtils;
import com.nexloko.lkl.module.erp.controller.admin.finance.receipt.vo.ErpFinanceReceiptPageReqVO;
import com.nexloko.lkl.module.erp.controller.admin.finance.receipt.vo.ErpFinanceReceiptRespVO;
import com.nexloko.lkl.module.erp.controller.admin.finance.receipt.vo.ErpFinanceReceiptSaveReqVO;
import com.nexloko.lkl.module.erp.convert.finance.receipt.ErpFinanceReceiptConvert;
import com.nexloko.lkl.module.erp.dal.dataobject.finance.receipt.ErpFinanceReceiptDO;
import com.nexloko.lkl.module.erp.service.finance.receipt.ErpFinanceReceiptService;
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

@Tag(name = "管理后台 - ERP 收款单")
@RestController
@RequestMapping("/erp/finance-receipt")
@Validated
public class ErpFinanceReceiptController {

    @Resource
    private ErpFinanceReceiptService financeReceiptService;

    @PostMapping("/create")
    @Operation(summary = "创建收款单")
    @PreAuthorize("@ss.hasPermission('erp:finance-receipt:create')")
    public CommonResult<Long> createFinanceReceipt(@Valid @RequestBody ErpFinanceReceiptSaveReqVO createReqVO) {
        return success(financeReceiptService.createFinanceReceipt(createReqVO));
    }

    @PutMapping("/update")
    @Operation(summary = "更新收款单")
    @PreAuthorize("@ss.hasPermission('erp:finance-receipt:update')")
    public CommonResult<Boolean> updateFinanceReceipt(@Valid @RequestBody ErpFinanceReceiptSaveReqVO updateReqVO) {
        financeReceiptService.updateFinanceReceipt(updateReqVO);
        return success(true);
    }

    @DeleteMapping("/delete")
    @Operation(summary = "删除收款单")
    @Parameter(name = "id", description = "编号", required = true)
    @PreAuthorize("@ss.hasPermission('erp:finance-receipt:delete')")
    public CommonResult<Boolean> deleteFinanceReceipt(@RequestParam("id") Long id) {
        financeReceiptService.deleteFinanceReceipt(id);
        return success(true);
    }

    @PutMapping("/audit")
    @Operation(summary = "审核收款单")
    @Parameter(name = "id", description = "编号", required = true)
    @PreAuthorize("@ss.hasPermission('erp:finance-receipt:update')")
    public CommonResult<Boolean> auditFinanceReceipt(@RequestParam("id") Long id) {
        financeReceiptService.auditFinanceReceipt(id);
        return success(true);
    }

    @GetMapping("/get")
    @Operation(summary = "获得收款单")
    @Parameter(name = "id", description = "编号", required = true, example = "1024")
    @PreAuthorize("@ss.hasPermission('erp:finance-receipt:query')")
    public CommonResult<ErpFinanceReceiptRespVO> getFinanceReceipt(@RequestParam("id") Long id) {
        return success(financeReceiptService.getFinanceReceiptDetail(id));
    }

    @GetMapping("/page")
    @Operation(summary = "获得收款单分页")
    @PreAuthorize("@ss.hasPermission('erp:finance-receipt:query')")
    public CommonResult<PageResult<ErpFinanceReceiptRespVO>> getFinanceReceiptPage(
            @Valid ErpFinanceReceiptPageReqVO pageReqVO) {
        return success(financeReceiptService.getFinanceReceiptDetailPage(pageReqVO));
    }

    @GetMapping("/list-all-simple")
    @Operation(summary = "获取收款单精简信息列表")
    public CommonResult<List<ErpFinanceReceiptRespVO>> getSimpleFinanceReceiptList() {
        List<ErpFinanceReceiptDO> list = financeReceiptService.getFinanceReceiptList();
        return success(ErpFinanceReceiptConvert.INSTANCE.convertList(list));
    }

    @GetMapping("/export-excel")
    @Operation(summary = "导出收款单 Excel")
    @PreAuthorize("@ss.hasPermission('erp:finance-receipt:export')")
    public void exportFinanceReceiptExcel(@Valid ErpFinanceReceiptPageReqVO pageReqVO,
            HttpServletResponse response) throws IOException {
        pageReqVO.setPageSize(PageParam.PAGE_SIZE_NONE);
        List<ErpFinanceReceiptRespVO> voList = financeReceiptService.getFinanceReceiptDetailPage(pageReqVO).getList();
        for (ErpFinanceReceiptRespVO vo : voList) {
            List<String> images = AttachmentExcelUtils.filterImages(vo.getAttachments());
            List<String> files = AttachmentExcelUtils.filterFiles(vo.getAttachments());
            vo.setAttachmentImages(images != null ? String.join("\n", images) : null);
            vo.setAttachmentFiles(files != null ? String.join("\n", files) : null);
        }
        ExcelUtils.write(response, "收款单数据.xls", "数据", ErpFinanceReceiptRespVO.class, voList);
    }

}