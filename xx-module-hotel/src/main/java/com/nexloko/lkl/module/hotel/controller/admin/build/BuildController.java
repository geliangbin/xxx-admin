package com.nexloko.lkl.module.hotel.controller.admin.build;

import com.nexloko.lkl.framework.apilog.core.annotation.ApiAccessLog;
import com.nexloko.lkl.framework.common.pojo.CommonResult;
import com.nexloko.lkl.framework.common.pojo.PageParam;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.common.util.object.BeanUtils;
import com.nexloko.lkl.framework.excel.core.util.ExcelUtils;
import com.nexloko.lkl.module.hotel.controller.admin.build.vo.BuildBatchCreateReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.build.vo.BuildPageReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.build.vo.BuildRespVO;
import com.nexloko.lkl.module.hotel.controller.admin.build.vo.BuildSaveReqVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.build.BuildDO;
import com.nexloko.lkl.module.hotel.service.build.BuildService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import javax.annotation.Resource;
import javax.servlet.http.HttpServletResponse;
import javax.validation.Valid;
import javax.validation.constraints.NotEmpty;
import javax.validation.constraints.NotNull;
import java.io.IOException;
import java.util.List;

import static com.nexloko.lkl.framework.apilog.core.enums.OperateTypeEnum.EXPORT;
import static com.nexloko.lkl.framework.common.pojo.CommonResult.success;

@Tag(name = "管理后台 - 楼栋")
@RestController
@RequestMapping("/hotel/build")
@Validated
public class BuildController {

    @Resource
    private BuildService buildService;

    @PostMapping("/create")
    @Operation(summary = "创建楼栋")
    @PreAuthorize("@ss.hasPermission('hotel:build:create')")
    public CommonResult<Long> createBuild(@Valid @RequestBody BuildSaveReqVO createReqVO) {
        return success(buildService.createBuild(createReqVO));
    }

    @PostMapping("/batch-create")
    @Operation(summary = "批量创建楼栋")
    @PreAuthorize("@ss.hasPermission('hotel:build:batch-create')")
    public CommonResult<Boolean> batchCreateBuild(@Valid @RequestBody BuildBatchCreateReqVO batchReqVO) {
        buildService.batchCreateBuild(batchReqVO);
        return success(true);
    }

    @PutMapping("/update")
    @Operation(summary = "更新楼栋")
    @PreAuthorize("@ss.hasPermission('hotel:build:update')")
    public CommonResult<Boolean> updateBuild(@Valid @RequestBody BuildSaveReqVO updateReqVO) {
        buildService.updateBuild(updateReqVO);
        return success(true);
    }

    @DeleteMapping("/delete")
    @Operation(summary = "删除楼栋")
    @Parameter(name = "id", description = "楼栋 ID", required = true)
    @Parameter(name = "storeId", description = "门店 ID", required = true)
    @PreAuthorize("@ss.hasPermission('hotel:build:delete')")
    public CommonResult<Boolean> deleteBuild(
            @RequestParam("id") @NotNull(message = "楼栋 ID 不能为空") Long id,
            @RequestParam("storeId") @NotNull(message = "门店 ID 不能为空") Long storeId) {
        buildService.deleteBuild(id, storeId);
        return success(true);
    }

    @DeleteMapping("/delete-list")
    @Operation(summary = "批量删除楼栋")
    @Parameter(name = "ids", description = "楼栋 ID 集合", required = true)
    @Parameter(name = "storeId", description = "门店 ID", required = true)
    @PreAuthorize("@ss.hasPermission('hotel:build:delete')")
    public CommonResult<Boolean> deleteBuildList(
            @RequestParam("ids") @NotEmpty(message = "楼栋 ID 不能为空") List<Long> ids,
            @RequestParam("storeId") @NotNull(message = "门店 ID 不能为空") Long storeId) {
        buildService.deleteBuildListByIds(ids, storeId);
        return success(true);
    }

    @GetMapping("/get")
    @Operation(summary = "获得楼栋")
    @Parameter(name = "id", description = "楼栋 ID", required = true, example = "1024")
    @Parameter(name = "storeId", description = "门店 ID", required = true, example = "2")
    @PreAuthorize("@ss.hasPermission('hotel:build:query')")
    public CommonResult<BuildRespVO> getBuild(
            @RequestParam("id") @NotNull(message = "楼栋 ID 不能为空") Long id,
            @RequestParam("storeId") @NotNull(message = "门店 ID 不能为空") Long storeId) {
        BuildDO build = buildService.getBuild(id, storeId);
        return success(BeanUtils.toBean(build, BuildRespVO.class));
    }

    @GetMapping("/page")
    @Operation(summary = "获得楼栋分页")
    @PreAuthorize("@ss.hasPermission('hotel:build:query')")
    public CommonResult<PageResult<BuildRespVO>> getBuildPage(@Valid BuildPageReqVO pageReqVO) {
        PageResult<BuildDO> pageResult = buildService.getBuildPage(pageReqVO);
        return success(BeanUtils.toBean(pageResult, BuildRespVO.class));
    }

    @GetMapping("/export-excel")
    @Operation(summary = "导出楼栋 Excel")
    @PreAuthorize("@ss.hasPermission('hotel:build:export')")
    @ApiAccessLog(operateType = EXPORT)
    public void exportBuildExcel(@Valid BuildPageReqVO pageReqVO,
                                 HttpServletResponse response) throws IOException {
        pageReqVO.setPageSize(PageParam.PAGE_SIZE_NONE);
        List<BuildDO> list = buildService.getBuildPage(pageReqVO).getList();

        ExcelUtils.write(
                response,
                "楼栋.xls",
                "数据",
                BuildRespVO.class,
                BeanUtils.toBean(list, BuildRespVO.class)
        );
    }

    @GetMapping("/list")
    @Operation(summary = "获得当前门店楼栋列表")
    @Parameter(name = "storeId", description = "门店 ID", required = true, example = "2")
    @PreAuthorize("@ss.hasPermission('hotel:build:query')")
    public CommonResult<List<BuildRespVO>> getBuildList(
            @RequestParam("storeId") @NotNull(message = "门店 ID 不能为空") Long storeId) {
        List<BuildDO> list = buildService.getBuildList(storeId);
        return success(BeanUtils.toBean(list, BuildRespVO.class));
    }

}