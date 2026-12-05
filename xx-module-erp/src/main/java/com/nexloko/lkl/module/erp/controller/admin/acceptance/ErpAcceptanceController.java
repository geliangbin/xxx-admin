package com.nexloko.lkl.module.erp.controller.admin.acceptance;

import com.nexloko.lkl.framework.common.pojo.CommonResult;
import com.nexloko.lkl.framework.common.pojo.PageParam;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.excel.core.util.AttachmentExcelUtils;
import com.nexloko.lkl.framework.excel.core.util.ExcelUtils;
import com.nexloko.lkl.module.erp.controller.admin.acceptance.vo.ErpAcceptancePageReqVO;
import com.nexloko.lkl.module.erp.controller.admin.acceptance.vo.ErpAcceptanceRespVO;
import com.nexloko.lkl.module.erp.controller.admin.acceptance.vo.ErpAcceptanceSaveReqVO;
import com.nexloko.lkl.module.erp.convert.acceptance.ErpAcceptanceConvert;
import com.nexloko.lkl.module.erp.dal.dataobject.acceptance.ErpAcceptanceDO;
import com.nexloko.lkl.module.erp.service.acceptance.ErpAcceptanceService;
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

@Tag(name = "管理后台 - ERP 验收")
@RestController
@RequestMapping("/erp/acceptance")
@Validated
public class ErpAcceptanceController {

    @Resource
    private ErpAcceptanceService acceptanceService;

    @PostMapping("/create")
    @Operation(summary = "创建验收记录")
    @PreAuthorize("@ss.hasPermission('erp:acceptance:create')")
    public CommonResult<Long> createAcceptance(@Valid @RequestBody ErpAcceptanceSaveReqVO createReqVO) {
        return success(acceptanceService.createAcceptance(createReqVO));
    }

    @PutMapping("/update")
    @Operation(summary = "更新验收记录")
    @PreAuthorize("@ss.hasPermission('erp:acceptance:update')")
    public CommonResult<Boolean> updateAcceptance(@Valid @RequestBody ErpAcceptanceSaveReqVO updateReqVO) {
        acceptanceService.updateAcceptance(updateReqVO);
        return success(true);
    }

    @DeleteMapping("/delete")
    @Operation(summary = "删除验收记录")
    @Parameter(name = "id", description = "编号", required = true)
    @PreAuthorize("@ss.hasPermission('erp:acceptance:delete')")
    public CommonResult<Boolean> deleteAcceptance(@RequestParam("id") Long id) {
        acceptanceService.deleteAcceptance(id);
        return success(true);
    }

    @GetMapping("/get")
    @Operation(summary = "获得验收记录")
    @Parameter(name = "id", description = "编号", required = true, example = "1024")
    @PreAuthorize("@ss.hasPermission('erp:acceptance:query')")
    public CommonResult<ErpAcceptanceRespVO> getAcceptance(@RequestParam("id") Long id) {
        ErpAcceptanceDO acceptance = acceptanceService.getAcceptance(id);
        return success(ErpAcceptanceConvert.INSTANCE.convert(acceptance));
    }

    @GetMapping("/page")
    @Operation(summary = "获得验收记录分页")
    @PreAuthorize("@ss.hasPermission('erp:acceptance:query')")
    public CommonResult<PageResult<ErpAcceptanceRespVO>> getAcceptancePage(@Valid ErpAcceptancePageReqVO pageReqVO) {
        PageResult<ErpAcceptanceDO> pageResult = acceptanceService.getAcceptancePage(pageReqVO);
        return success(ErpAcceptanceConvert.INSTANCE.convertPage(pageResult));
    }

    @GetMapping("/list-all-simple")
    @Operation(summary = "获取验收记录精简信息列表")
    public CommonResult<List<ErpAcceptanceRespVO>> getSimpleAcceptanceList() {
        List<ErpAcceptanceDO> list = acceptanceService.getAcceptanceList();
        return success(ErpAcceptanceConvert.INSTANCE.convertList(list));
    }

    @GetMapping("/export-excel")
    @Operation(summary = "导出验收记录 Excel")
    @PreAuthorize("@ss.hasPermission('erp:acceptance:export')")
    public void exportAcceptanceExcel(@Valid ErpAcceptancePageReqVO pageReqVO,
            HttpServletResponse response) throws IOException {
        pageReqVO.setPageSize(PageParam.PAGE_SIZE_NONE);
        List<ErpAcceptanceDO> list = acceptanceService.getAcceptancePage(pageReqVO).getList();
        List<ErpAcceptanceRespVO> voList = ErpAcceptanceConvert.INSTANCE.convertList(list);
        for (ErpAcceptanceRespVO vo : voList) {
            List<String> images = AttachmentExcelUtils.filterImages(vo.getAttachments());
            List<String> files = AttachmentExcelUtils.filterFiles(vo.getAttachments());
            vo.setAttachmentImages(images != null ? String.join("\n", images) : null);
            vo.setAttachmentFiles(files != null ? String.join("\n", files) : null);
        }
        ExcelUtils.write(response, "验收记录数据.xls", "数据", ErpAcceptanceRespVO.class, voList);
    }

}