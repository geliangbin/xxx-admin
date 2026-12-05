package com.nexloko.lkl.module.erp.controller.admin.installation;

import com.nexloko.lkl.framework.common.pojo.CommonResult;
import com.nexloko.lkl.framework.common.pojo.PageParam;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.excel.core.util.AttachmentExcelUtils;
import com.nexloko.lkl.framework.excel.core.util.ExcelUtils;
import com.nexloko.lkl.module.erp.controller.admin.installation.vo.ErpInstallationPageReqVO;
import com.nexloko.lkl.module.erp.controller.admin.installation.vo.ErpInstallationRespVO;
import com.nexloko.lkl.module.erp.controller.admin.installation.vo.ErpInstallationSaveReqVO;
import com.nexloko.lkl.module.erp.convert.installation.ErpInstallationConvert;
import com.nexloko.lkl.module.erp.dal.dataobject.installation.ErpInstallationDO;
import com.nexloko.lkl.module.erp.service.installation.ErpInstallationService;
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

@Tag(name = "管理后台 - ERP 安装")
@RestController
@RequestMapping("/erp/installation")
@Validated
public class ErpInstallationController {

    @Resource
    private ErpInstallationService installationService;

    @PostMapping("/create")
    @Operation(summary = "创建安装记录")
    @PreAuthorize("@ss.hasPermission('erp:installation:create')")
    public CommonResult<Long> createInstallation(@Valid @RequestBody ErpInstallationSaveReqVO createReqVO) {
        return success(installationService.createInstallation(createReqVO));
    }

    @PutMapping("/update")
    @Operation(summary = "更新安装记录")
    @PreAuthorize("@ss.hasPermission('erp:installation:update')")
    public CommonResult<Boolean> updateInstallation(@Valid @RequestBody ErpInstallationSaveReqVO updateReqVO) {
        installationService.updateInstallation(updateReqVO);
        return success(true);
    }

    @DeleteMapping("/delete")
    @Operation(summary = "删除安装记录")
    @Parameter(name = "id", description = "编号", required = true)
    @PreAuthorize("@ss.hasPermission('erp:installation:delete')")
    public CommonResult<Boolean> deleteInstallation(@RequestParam("id") Long id) {
        installationService.deleteInstallation(id);
        return success(true);
    }

    @GetMapping("/get")
    @Operation(summary = "获得安装记录")
    @Parameter(name = "id", description = "编号", required = true, example = "1024")
    @PreAuthorize("@ss.hasPermission('erp:installation:query')")
    public CommonResult<ErpInstallationRespVO> getInstallation(@RequestParam("id") Long id) {
        ErpInstallationDO installation = installationService.getInstallation(id);
        return success(ErpInstallationConvert.INSTANCE.convert(installation));
    }

    @GetMapping("/page")
    @Operation(summary = "获得安装记录分页")
    @PreAuthorize("@ss.hasPermission('erp:installation:query')")
    public CommonResult<PageResult<ErpInstallationRespVO>> getInstallationPage(
            @Valid ErpInstallationPageReqVO pageReqVO) {
        PageResult<ErpInstallationDO> pageResult = installationService.getInstallationPage(pageReqVO);
        return success(ErpInstallationConvert.INSTANCE.convertPage(pageResult));
    }

    @GetMapping("/list-all-simple")
    @Operation(summary = "获取安装记录精简信息列表")
    public CommonResult<List<ErpInstallationRespVO>> getSimpleInstallationList() {
        List<ErpInstallationDO> list = installationService.getInstallationList();
        return success(ErpInstallationConvert.INSTANCE.convertList(list));
    }

    @GetMapping("/export-excel")
    @Operation(summary = "导出安装记录 Excel")
    @PreAuthorize("@ss.hasPermission('erp:installation:export')")
    public void exportInstallationExcel(@Valid ErpInstallationPageReqVO pageReqVO,
            HttpServletResponse response) throws IOException {
        pageReqVO.setPageSize(PageParam.PAGE_SIZE_NONE);
        List<ErpInstallationDO> list = installationService.getInstallationPage(pageReqVO).getList();
        List<ErpInstallationRespVO> voList = ErpInstallationConvert.INSTANCE.convertList(list);
        for (ErpInstallationRespVO vo : voList) {
            List<String> images = AttachmentExcelUtils.filterImages(vo.getAttachments());
            List<String> files = AttachmentExcelUtils.filterFiles(vo.getAttachments());
            vo.setAttachmentImages(images != null ? String.join("\n", images) : null);
            vo.setAttachmentFiles(files != null ? String.join("\n", files) : null);
        }
        ExcelUtils.write(response, "安装记录数据.xls", "数据", ErpInstallationRespVO.class, voList);
    }

}