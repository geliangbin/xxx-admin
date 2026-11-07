package com.nexloko.lkl.module.erp.controller.admin.purchase;

import com.nexloko.lkl.framework.common.pojo.CommonResult;
import com.nexloko.lkl.framework.common.pojo.PageParam;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.excel.core.util.AttachmentExcelUtils;
import com.nexloko.lkl.framework.excel.core.util.ExcelUtils;
import com.nexloko.lkl.module.erp.controller.admin.purchase.vo.ErpPurchasePageReqVO;
import com.nexloko.lkl.module.erp.controller.admin.purchase.vo.ErpPurchaseRespVO;
import com.nexloko.lkl.module.erp.controller.admin.purchase.vo.ErpPurchaseSaveReqVO;
import com.nexloko.lkl.module.erp.convert.purchase.ErpPurchaseConvert;
import com.nexloko.lkl.module.erp.dal.dataobject.purchase.ErpPurchaseDO;
import com.nexloko.lkl.module.erp.service.purchase.ErpPurchaseService;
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

@Tag(name = "管理后台 - ERP 采购")
@RestController
@RequestMapping("/erp/purchase")
@Validated
public class ErpPurchaseController {

    @Resource
    private ErpPurchaseService purchaseService;

    @PostMapping("/create")
    @Operation(summary = "创建采购单")
    @PreAuthorize("@ss.hasPermission('erp:purchase:create')")
    public CommonResult<Long> createPurchase(@Valid @RequestBody ErpPurchaseSaveReqVO createReqVO) {
        return success(purchaseService.createPurchase(createReqVO));
    }

    @PutMapping("/update")
    @Operation(summary = "更新采购单")
    @PreAuthorize("@ss.hasPermission('erp:purchase:update')")
    public CommonResult<Boolean> updatePurchase(@Valid @RequestBody ErpPurchaseSaveReqVO updateReqVO) {
        purchaseService.updatePurchase(updateReqVO);
        return success(true);
    }

    @DeleteMapping("/delete")
    @Operation(summary = "删除采购单")
    @Parameter(name = "id", description = "编号", required = true)
    @PreAuthorize("@ss.hasPermission('erp:purchase:delete')")
    public CommonResult<Boolean> deletePurchase(@RequestParam("id") Long id) {
        purchaseService.deletePurchase(id);
        return success(true);
    }

    @GetMapping("/get")
    @Operation(summary = "获得采购单")
    @Parameter(name = "id", description = "编号", required = true, example = "1024")
    @PreAuthorize("@ss.hasPermission('erp:purchase:query')")
    public CommonResult<ErpPurchaseRespVO> getPurchase(@RequestParam("id") Long id) {
        ErpPurchaseDO purchase = purchaseService.getPurchase(id);
        return success(ErpPurchaseConvert.INSTANCE.convert(purchase));
    }

    @GetMapping("/page")
    @Operation(summary = "获得采购单分页")
    @PreAuthorize("@ss.hasPermission('erp:purchase:query')")
    public CommonResult<PageResult<ErpPurchaseRespVO>> getPurchasePage(@Valid ErpPurchasePageReqVO pageReqVO) {
        PageResult<ErpPurchaseDO> pageResult = purchaseService.getPurchasePage(pageReqVO);
        return success(ErpPurchaseConvert.INSTANCE.convertPage(pageResult));
    }

    @GetMapping("/list-all-simple")
    @Operation(summary = "获取采购单精简信息列表")
    public CommonResult<List<ErpPurchaseRespVO>> getSimplePurchaseList() {
        List<ErpPurchaseDO> list = purchaseService.getPurchaseList();
        return success(ErpPurchaseConvert.INSTANCE.convertList(list));
    }

    @GetMapping("/export-excel")
    @Operation(summary = "导出采购单 Excel")
    @PreAuthorize("@ss.hasPermission('erp:purchase:export')")
    public void exportPurchaseExcel(@Valid ErpPurchasePageReqVO pageReqVO,
            HttpServletResponse response) throws IOException {
        pageReqVO.setPageSize(PageParam.PAGE_SIZE_NONE);
        List<ErpPurchaseDO> list = purchaseService.getPurchasePage(pageReqVO).getList();
        List<ErpPurchaseRespVO> voList = ErpPurchaseConvert.INSTANCE.convertList(list);
        for (ErpPurchaseRespVO vo : voList) {
            List<String> images = AttachmentExcelUtils.filterImages(vo.getAttachments());
            List<String> files = AttachmentExcelUtils.filterFiles(vo.getAttachments());
            vo.setAttachmentImages(images != null ? String.join("\n", images) : null);
            vo.setAttachmentFiles(files != null ? String.join("\n", files) : null);
        }
        ExcelUtils.write(response, "采购单数据.xls", "数据", ErpPurchaseRespVO.class, voList);
    }

}