package com.nexloko.lkl.module.erp.controller.admin.installer;

import com.nexloko.lkl.framework.common.pojo.CommonResult;
import com.nexloko.lkl.framework.common.pojo.PageParam;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.excel.core.util.ExcelUtils;
import com.nexloko.lkl.module.erp.controller.admin.installer.vo.ErpInstallerPageReqVO;
import com.nexloko.lkl.module.erp.controller.admin.installer.vo.ErpInstallerRespVO;
import com.nexloko.lkl.module.erp.controller.admin.installer.vo.ErpInstallerSaveReqVO;
import com.nexloko.lkl.module.erp.convert.installer.ErpInstallerConvert;
import com.nexloko.lkl.module.erp.dal.dataobject.installer.ErpInstallerDO;
import com.nexloko.lkl.module.erp.service.installer.ErpInstallerService;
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

@Tag(name = "管理后台 - ERP 安装师傅")
@RestController
@RequestMapping("/erp/installer")
@Validated
public class ErpInstallerController {

    @Resource
    private ErpInstallerService installerService;

    @PostMapping("/create")
    @Operation(summary = "创建安装师傅")
    @PreAuthorize("@ss.hasPermission('erp:installer:create')")
    public CommonResult<Long> createInstaller(@Valid @RequestBody ErpInstallerSaveReqVO createReqVO) {
        return success(installerService.createInstaller(createReqVO));
    }

    @PutMapping("/update")
    @Operation(summary = "更新安装师傅")
    @PreAuthorize("@ss.hasPermission('erp:installer:update')")
    public CommonResult<Boolean> updateInstaller(@Valid @RequestBody ErpInstallerSaveReqVO updateReqVO) {
        installerService.updateInstaller(updateReqVO);
        return success(true);
    }

    @DeleteMapping("/delete")
    @Operation(summary = "删除安装师傅")
    @Parameter(name = "id", description = "编号", required = true)
    @PreAuthorize("@ss.hasPermission('erp:installer:delete')")
    public CommonResult<Boolean> deleteInstaller(@RequestParam("id") Long id) {
        installerService.deleteInstaller(id);
        return success(true);
    }

    @GetMapping("/get")
    @Operation(summary = "获得安装师傅")
    @Parameter(name = "id", description = "编号", required = true, example = "1024")
    @PreAuthorize("@ss.hasPermission('erp:installer:query')")
    public CommonResult<ErpInstallerRespVO> getInstaller(@RequestParam("id") Long id) {
        ErpInstallerDO installer = installerService.getInstaller(id);
        return success(ErpInstallerConvert.INSTANCE.convert(installer));
    }

    @GetMapping("/page")
    @Operation(summary = "获得安装师傅分页")
    @PreAuthorize("@ss.hasPermission('erp:installer:query')")
    public CommonResult<PageResult<ErpInstallerRespVO>> getInstallerPage(@Valid ErpInstallerPageReqVO pageReqVO) {
        PageResult<ErpInstallerDO> pageResult = installerService.getInstallerPage(pageReqVO);
        return success(ErpInstallerConvert.INSTANCE.convertPage(pageResult));
    }

    @GetMapping("/list-all-simple")
    @Operation(summary = "获取安装师傅精简信息列表")
    public CommonResult<List<ErpInstallerRespVO>> getSimpleInstallerList() {
        List<ErpInstallerDO> list = installerService.getInstallerList();
        return success(ErpInstallerConvert.INSTANCE.convertList(list));
    }

    @GetMapping("/export-excel")
    @Operation(summary = "导出安装师傅 Excel")
    @PreAuthorize("@ss.hasPermission('erp:installer:export')")
    public void exportInstallerExcel(@Valid ErpInstallerPageReqVO pageReqVO,
                                      HttpServletResponse response) throws IOException {
        pageReqVO.setPageSize(PageParam.PAGE_SIZE_NONE);
        List<ErpInstallerDO> list = installerService.getInstallerPage(pageReqVO).getList();
        ExcelUtils.write(response, "安装师傅数据.xls", "数据", ErpInstallerRespVO.class,
                ErpInstallerConvert.INSTANCE.convertList(list));
    }

}