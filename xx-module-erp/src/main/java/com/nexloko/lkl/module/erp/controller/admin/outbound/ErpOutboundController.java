package com.nexloko.lkl.module.erp.controller.admin.outbound;

import com.nexloko.lkl.framework.common.pojo.CommonResult;
import com.nexloko.lkl.framework.common.pojo.PageParam;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.excel.core.util.AttachmentExcelUtils;
import com.nexloko.lkl.framework.excel.core.util.ExcelUtils;
import com.nexloko.lkl.module.erp.controller.admin.outbound.vo.ErpOutboundPageReqVO;
import com.nexloko.lkl.module.erp.controller.admin.outbound.vo.ErpOutboundRespVO;
import com.nexloko.lkl.module.erp.controller.admin.outbound.vo.ErpOutboundSaveReqVO;
import com.nexloko.lkl.module.erp.convert.outbound.ErpOutboundConvert;
import com.nexloko.lkl.module.erp.dal.dataobject.outbound.ErpOutboundDO;
import com.nexloko.lkl.module.erp.service.outbound.ErpOutboundService;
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

@Tag(name = "管理后台 - ERP 出库")
@RestController
@RequestMapping("/erp/outbound")
@Validated
public class ErpOutboundController {

    @Resource
    private ErpOutboundService outboundService;

    @PostMapping("/create")
    @Operation(summary = "创建出库单")
    @PreAuthorize("@ss.hasPermission('erp:outbound:create')")
    public CommonResult<Long> createOutbound(@Valid @RequestBody ErpOutboundSaveReqVO createReqVO) {
        return success(outboundService.createOutbound(createReqVO));
    }

    @PutMapping("/update")
    @Operation(summary = "更新出库单")
    @PreAuthorize("@ss.hasPermission('erp:outbound:update')")
    public CommonResult<Boolean> updateOutbound(@Valid @RequestBody ErpOutboundSaveReqVO updateReqVO) {
        outboundService.updateOutbound(updateReqVO);
        return success(true);
    }

    @DeleteMapping("/delete")
    @Operation(summary = "删除出库单")
    @Parameter(name = "id", description = "编号", required = true)
    @PreAuthorize("@ss.hasPermission('erp:outbound:delete')")
    public CommonResult<Boolean> deleteOutbound(@RequestParam("id") Long id) {
        outboundService.deleteOutbound(id);
        return success(true);
    }

    @GetMapping("/get")
    @Operation(summary = "获得出库单")
    @Parameter(name = "id", description = "编号", required = true, example = "1024")
    @PreAuthorize("@ss.hasPermission('erp:outbound:query')")
    public CommonResult<ErpOutboundRespVO> getOutbound(@RequestParam("id") Long id) {
        ErpOutboundDO outbound = outboundService.getOutbound(id);
        return success(ErpOutboundConvert.INSTANCE.convert(outbound));
    }

    @GetMapping("/page")
    @Operation(summary = "获得出库单分页")
    @PreAuthorize("@ss.hasPermission('erp:outbound:query')")
    public CommonResult<PageResult<ErpOutboundRespVO>> getOutboundPage(@Valid ErpOutboundPageReqVO pageReqVO) {
        PageResult<ErpOutboundDO> pageResult = outboundService.getOutboundPage(pageReqVO);
        return success(ErpOutboundConvert.INSTANCE.convertPage(pageResult));
    }

    @GetMapping("/list-all-simple")
    @Operation(summary = "获取出库单精简信息列表")
    public CommonResult<List<ErpOutboundRespVO>> getSimpleOutboundList() {
        List<ErpOutboundDO> list = outboundService.getOutboundList();
        return success(ErpOutboundConvert.INSTANCE.convertList(list));
    }

    @GetMapping("/export-excel")
    @Operation(summary = "导出出库单 Excel")
    @PreAuthorize("@ss.hasPermission('erp:outbound:export')")
    public void exportOutboundExcel(@Valid ErpOutboundPageReqVO pageReqVO,
            HttpServletResponse response) throws IOException {
        pageReqVO.setPageSize(PageParam.PAGE_SIZE_NONE);
        List<ErpOutboundDO> list = outboundService.getOutboundPage(pageReqVO).getList();
        List<ErpOutboundRespVO> voList = ErpOutboundConvert.INSTANCE.convertList(list);
        for (ErpOutboundRespVO vo : voList) {
            List<String> images = AttachmentExcelUtils.filterImages(vo.getAttachments());
            List<String> files = AttachmentExcelUtils.filterFiles(vo.getAttachments());
            vo.setAttachmentImages(images != null ? String.join("\n", images) : null);
            vo.setAttachmentFiles(files != null ? String.join("\n", files) : null);
        }
        ExcelUtils.write(response, "出库单数据.xls", "数据", ErpOutboundRespVO.class, voList);
    }

}