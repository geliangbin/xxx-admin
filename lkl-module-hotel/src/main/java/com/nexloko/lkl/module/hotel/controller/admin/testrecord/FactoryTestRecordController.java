package com.nexloko.lkl.module.hotel.controller.admin.testrecord;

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

import com.nexloko.lkl.module.hotel.controller.admin.testrecord.vo.*;
import com.nexloko.lkl.module.hotel.dal.dataobject.testrecord.FactoryTestRecordDO;
import com.nexloko.lkl.module.hotel.service.testrecord.FactoryTestRecordService;

@Tag(name = "管理后台 - 工厂测试-蓝牙测试记录查看")
@RestController
@RequestMapping("/hotel/factory-test-record")
@Validated
public class FactoryTestRecordController {

    @Resource
    private FactoryTestRecordService factoryTestRecordService;

    @PostMapping("/create")
    @Operation(summary = "创建工厂测试记录")
    @PreAuthorize("@ss.hasPermission('hotel:factory-test-record:create')")
    public CommonResult<Long> createFactoryTestRecord(@Valid @RequestBody FactoryTestRecordSaveReqVO createReqVO) {
        return success(factoryTestRecordService.createFactoryTestRecord(createReqVO));
    }

    @PutMapping("/update")
    @Operation(summary = "更新工厂测试记录")
    @PreAuthorize("@ss.hasPermission('hotel:factory-test-record:update')")
    public CommonResult<Boolean> updateFactoryTestRecord(@Valid @RequestBody FactoryTestRecordSaveReqVO updateReqVO) {
        factoryTestRecordService.updateFactoryTestRecord(updateReqVO);
        return success(true);
    }

    @DeleteMapping("/delete")
    @Operation(summary = "删除工厂测试记录")
    @Parameter(name = "id", description = "编号", required = true)
    @PreAuthorize("@ss.hasPermission('hotel:factory-test-record:delete')")
    public CommonResult<Boolean> deleteFactoryTestRecord(@RequestParam("id") Long id) {
        factoryTestRecordService.deleteFactoryTestRecord(id);
        return success(true);
    }

    @DeleteMapping("/delete-list")
    @Parameter(name = "ids", description = "编号", required = true)
    @Operation(summary = "批量删除工厂测试记录")
                @PreAuthorize("@ss.hasPermission('hotel:factory-test-record:delete')")
    public CommonResult<Boolean> deleteFactoryTestRecordList(@RequestParam("ids") List<Long> ids) {
        factoryTestRecordService.deleteFactoryTestRecordListByIds(ids);
        return success(true);
    }

    @GetMapping("/get")
    @Operation(summary = "获得工厂测试记录")
    @Parameter(name = "id", description = "编号", required = true, example = "1024")
    @PreAuthorize("@ss.hasPermission('hotel:factory-test-record:query')")
    public CommonResult<FactoryTestRecordRespVO> getFactoryTestRecord(@RequestParam("id") Long id) {
        FactoryTestRecordDO factoryTestRecord = factoryTestRecordService.getFactoryTestRecord(id);
        return success(BeanUtils.toBean(factoryTestRecord, FactoryTestRecordRespVO.class));
    }

    @GetMapping("/page")
    @Operation(summary = "获得工厂测试记录分页")
    @PreAuthorize("@ss.hasPermission('hotel:factory-test-record:query')")
    public CommonResult<PageResult<FactoryTestRecordRespVO>> getFactoryTestRecordPage(@Valid FactoryTestRecordPageReqVO pageReqVO) {
        PageResult<FactoryTestRecordDO> pageResult = factoryTestRecordService.getFactoryTestRecordPage(pageReqVO);
        return success(BeanUtils.toBean(pageResult, FactoryTestRecordRespVO.class));
    }

    @GetMapping("/export-excel")
    @Operation(summary = "导出工厂测试记录 Excel")
    @PreAuthorize("@ss.hasPermission('hotel:factory-test-record:export')")
    @ApiAccessLog(operateType = EXPORT)
    public void exportFactoryTestRecordExcel(@Valid FactoryTestRecordPageReqVO pageReqVO,
              HttpServletResponse response) throws IOException {
        pageReqVO.setPageSize(PageParam.PAGE_SIZE_NONE);
        List<FactoryTestRecordDO> list = factoryTestRecordService.getFactoryTestRecordPage(pageReqVO).getList();
        // 导出 Excel
        ExcelUtils.write(response, "工厂测试记录.xls", "数据", FactoryTestRecordRespVO.class,
                        BeanUtils.toBean(list, FactoryTestRecordRespVO.class));
    }

}