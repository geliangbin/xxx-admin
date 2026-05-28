package com.nexloko.lkl.module.hotel.controller.admin.bedtype;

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

import com.nexloko.lkl.module.hotel.controller.admin.bedtype.vo.*;
import com.nexloko.lkl.module.hotel.dal.dataobject.bedtype.BedTypeDO;
import com.nexloko.lkl.module.hotel.service.bedtype.BedTypeService;

@Tag(name = "管理后台 - 床位类型")
@RestController
@RequestMapping("/hotel/bed-type")
@Validated
public class BedTypeController {

    @Resource
    private BedTypeService bedTypeService;

    @PostMapping("/create")
    @Operation(summary = "创建床位类型")
    @PreAuthorize("@ss.hasPermission('hotel:bed-type:create')")
    public CommonResult<Long> createBedType(@Valid @RequestBody BedTypeSaveReqVO createReqVO) {
        return success(bedTypeService.createBedType(createReqVO));
    }

    @PutMapping("/update")
    @Operation(summary = "更新床位类型")
    @PreAuthorize("@ss.hasPermission('hotel:bed-type:update')")
    public CommonResult<Boolean> updateBedType(@Valid @RequestBody BedTypeSaveReqVO updateReqVO) {
        bedTypeService.updateBedType(updateReqVO);
        return success(true);
    }

    @DeleteMapping("/delete")
    @Operation(summary = "删除床位类型")
    @Parameter(name = "id", description = "编号", required = true)
    @PreAuthorize("@ss.hasPermission('hotel:bed-type:delete')")
    public CommonResult<Boolean> deleteBedType(@RequestParam("id") Long id) {
        bedTypeService.deleteBedType(id);
        return success(true);
    }

    @DeleteMapping("/delete-list")
    @Parameter(name = "ids", description = "编号", required = true)
    @Operation(summary = "批量删除床位类型")
                @PreAuthorize("@ss.hasPermission('hotel:bed-type:delete')")
    public CommonResult<Boolean> deleteBedTypeList(@RequestParam("ids") List<Long> ids) {
        bedTypeService.deleteBedTypeListByIds(ids);
        return success(true);
    }

    @GetMapping("/get")
    @Operation(summary = "获得床位类型")
    @Parameter(name = "id", description = "编号", required = true, example = "1024")
    @PreAuthorize("@ss.hasPermission('hotel:bed-type:query')")
    public CommonResult<BedTypeRespVO> getBedType(@RequestParam("id") Long id) {
        BedTypeDO bedType = bedTypeService.getBedType(id);
        return success(BeanUtils.toBean(bedType, BedTypeRespVO.class));
    }

    @GetMapping("/page")
    @Operation(summary = "获得床位类型分页")
    @PreAuthorize("@ss.hasPermission('hotel:bed-type:query')")
    public CommonResult<PageResult<BedTypeRespVO>> getBedTypePage(@Valid BedTypePageReqVO pageReqVO) {
        PageResult<BedTypeDO> pageResult = bedTypeService.getBedTypePage(pageReqVO);
        return success(BeanUtils.toBean(pageResult, BedTypeRespVO.class));
    }

    @GetMapping("/export-excel")
    @Operation(summary = "导出床位类型 Excel")
    @PreAuthorize("@ss.hasPermission('hotel:bed-type:export')")
    @ApiAccessLog(operateType = EXPORT)
    public void exportBedTypeExcel(@Valid BedTypePageReqVO pageReqVO,
              HttpServletResponse response) throws IOException {
        pageReqVO.setPageSize(PageParam.PAGE_SIZE_NONE);
        List<BedTypeDO> list = bedTypeService.getBedTypePage(pageReqVO).getList();
        // 导出 Excel
        ExcelUtils.write(response, "床位类型.xls", "数据", BedTypeRespVO.class,
                        BeanUtils.toBean(list, BedTypeRespVO.class));
    }

}