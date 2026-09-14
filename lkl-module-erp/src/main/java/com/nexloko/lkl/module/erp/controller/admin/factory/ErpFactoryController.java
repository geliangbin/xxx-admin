package com.nexloko.lkl.module.erp.controller.admin.factory;

import com.nexloko.lkl.framework.common.pojo.CommonResult;
import com.nexloko.lkl.framework.common.pojo.PageParam;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.excel.core.util.ExcelUtils;
import com.nexloko.lkl.module.erp.controller.admin.factory.vo.ErpFactoryPageReqVO;
import com.nexloko.lkl.module.erp.controller.admin.factory.vo.ErpFactoryRespVO;
import com.nexloko.lkl.module.erp.controller.admin.factory.vo.ErpFactorySaveReqVO;
import com.nexloko.lkl.module.erp.convert.factory.ErpFactoryConvert;
import com.nexloko.lkl.module.erp.dal.dataobject.factory.ErpFactoryDO;
import com.nexloko.lkl.module.erp.service.factory.ErpFactoryService;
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

@Tag(name = "管理后台 - ERP 工厂")
@RestController
@RequestMapping("/erp/factory")
@Validated
public class ErpFactoryController {

    @Resource
    private ErpFactoryService factoryService;

    @PostMapping("/create")
    @Operation(summary = "创建工厂")
    @PreAuthorize("@ss.hasPermission('erp:factory:create')")
    public CommonResult<Long> createFactory(@Valid @RequestBody ErpFactorySaveReqVO createReqVO) {
        return success(factoryService.createFactory(createReqVO));
    }

    @PutMapping("/update")
    @Operation(summary = "更新工厂")
    @PreAuthorize("@ss.hasPermission('erp:factory:update')")
    public CommonResult<Boolean> updateFactory(@Valid @RequestBody ErpFactorySaveReqVO updateReqVO) {
        factoryService.updateFactory(updateReqVO);
        return success(true);
    }

    @DeleteMapping("/delete")
    @Operation(summary = "删除工厂")
    @Parameter(name = "id", description = "编号", required = true)
    @PreAuthorize("@ss.hasPermission('erp:factory:delete')")
    public CommonResult<Boolean> deleteFactory(@RequestParam("id") Long id) {
        factoryService.deleteFactory(id);
        return success(true);
    }

    @GetMapping("/get")
    @Operation(summary = "获得工厂")
    @Parameter(name = "id", description = "编号", required = true, example = "1024")
    @PreAuthorize("@ss.hasPermission('erp:factory:query')")
    public CommonResult<ErpFactoryRespVO> getFactory(@RequestParam("id") Long id) {
        ErpFactoryDO factory = factoryService.getFactory(id);
        return success(ErpFactoryConvert.INSTANCE.convert(factory));
    }

    @GetMapping("/page")
    @Operation(summary = "获得工厂分页")
    @PreAuthorize("@ss.hasPermission('erp:factory:query')")
    public CommonResult<PageResult<ErpFactoryRespVO>> getFactoryPage(@Valid ErpFactoryPageReqVO pageReqVO) {
        PageResult<ErpFactoryDO> pageResult = factoryService.getFactoryPage(pageReqVO);
        return success(ErpFactoryConvert.INSTANCE.convertPage(pageResult));
    }

    @GetMapping("/list-all-simple")
    @Operation(summary = "获取工厂精简信息列表")
    public CommonResult<List<ErpFactoryRespVO>> getSimpleFactoryList() {
        List<ErpFactoryDO> list = factoryService.getFactoryList();
        return success(ErpFactoryConvert.INSTANCE.convertList(list));
    }

    @GetMapping("/export-excel")
    @Operation(summary = "导出工厂 Excel")
    @PreAuthorize("@ss.hasPermission('erp:factory:export')")
    public void exportFactoryExcel(@Valid ErpFactoryPageReqVO pageReqVO,
                                    HttpServletResponse response) throws IOException {
        pageReqVO.setPageSize(PageParam.PAGE_SIZE_NONE);
        List<ErpFactoryDO> list = factoryService.getFactoryPage(pageReqVO).getList();
        ExcelUtils.write(response, "工厂数据.xls", "数据", ErpFactoryRespVO.class,
                ErpFactoryConvert.INSTANCE.convertList(list));
    }

}