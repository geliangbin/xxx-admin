package com.nexloko.lkl.module.hotel.controller.admin.version;

import org.springframework.web.bind.annotation.*;
import javax.annotation.Resource;
import javax.annotation.security.PermitAll;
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

import com.nexloko.lkl.module.hotel.controller.admin.version.vo.*;
import com.nexloko.lkl.module.hotel.dal.dataobject.version.VersionDO;
import com.nexloko.lkl.module.hotel.service.version.VersionService;

@Tag(name = "管理后台 - 版本升级")
@RestController
@RequestMapping("/hotel/version")
@Validated
public class VersionController {

    @Resource
    private VersionService versionService;

    @PostMapping("/create")
    @Operation(summary = "创建版本升级")
    @PreAuthorize("@ss.hasPermission('hotel:version:create')")
    public CommonResult<Long> createVersion(@Valid @RequestBody VersionSaveReqVO createReqVO) {
        return success(versionService.createVersion(createReqVO));
    }

    @PutMapping("/update")
    @Operation(summary = "更新版本升级")
    @PreAuthorize("@ss.hasPermission('hotel:version:update')")
    public CommonResult<Boolean> updateVersion(@Valid @RequestBody VersionSaveReqVO updateReqVO) {
        versionService.updateVersion(updateReqVO);
        return success(true);
    }

    @DeleteMapping("/delete")
    @Operation(summary = "删除版本升级")
    @Parameter(name = "id", description = "编号", required = true)
    @PreAuthorize("@ss.hasPermission('hotel:version:delete')")
    public CommonResult<Boolean> deleteVersion(@RequestParam("id") Long id) {
        versionService.deleteVersion(id);
        return success(true);
    }

    @DeleteMapping("/delete-list")
    @Parameter(name = "ids", description = "编号", required = true)
    @Operation(summary = "批量删除版本升级")
                @PreAuthorize("@ss.hasPermission('hotel:version:delete')")
    public CommonResult<Boolean> deleteVersionList(@RequestParam("ids") List<Long> ids) {
        versionService.deleteVersionListByIds(ids);
        return success(true);
    }

    @GetMapping("/get")
    @Operation(summary = "获得版本升级")
    @Parameter(name = "id", description = "编号", required = true, example = "1024")
    @PreAuthorize("@ss.hasPermission('hotel:version:query')")
    public CommonResult<VersionRespVO> getVersion(@RequestParam("id") Long id) {
        VersionDO version = versionService.getVersion(id);
        return success(BeanUtils.toBean(version, VersionRespVO.class));
    }

    @GetMapping("/page")
    @Operation(summary = "获得版本升级分页")
    @PreAuthorize("@ss.hasPermission('hotel:version:query')")
    public CommonResult<PageResult<VersionRespVO>> getVersionPage(@Valid VersionPageReqVO pageReqVO) {
        PageResult<VersionDO> pageResult = versionService.getVersionPage(pageReqVO);
        return success(BeanUtils.toBean(pageResult, VersionRespVO.class));
    }

    @GetMapping("/match-hardware-model")
    @Operation(summary = "按硬件型号匹配产品")
    @PreAuthorize("@ss.hasAnyPermissions('hotel:version:query','hotel:version:create','hotel:version:update')")
    public CommonResult<VersionHardwareMatchRespVO> matchHardwareModel(
            @RequestParam("deviceModel") @NotBlank(message = "硬件型号不能为空") String deviceModel) {
        return success(versionService.matchHardwareModel(deviceModel));
    }

    @GetMapping("/product-options")
    @Operation(summary = "获得版本管理可选产品/型号组合")
    @PreAuthorize("@ss.hasAnyPermissions('hotel:version:query','hotel:version:create','hotel:version:update')")
    public CommonResult<List<VersionProductOptionRespVO>> getProductOptions() {
        return success(versionService.getProductOptions());
    }

    @GetMapping("/export-excel")
    @Operation(summary = "导出版本升级 Excel")
    @PreAuthorize("@ss.hasPermission('hotel:version:export')")
    @ApiAccessLog(operateType = EXPORT)
    public void exportVersionExcel(@Valid VersionPageReqVO pageReqVO,
              HttpServletResponse response) throws IOException {
        pageReqVO.setPageSize(PageParam.PAGE_SIZE_NONE);
        List<VersionDO> list = versionService.getVersionPage(pageReqVO).getList();
        // 导出 Excel
        ExcelUtils.write(response, "版本升级.xls", "数据", VersionRespVO.class,
                        BeanUtils.toBean(list, VersionRespVO.class));
    }


    /**
     * 兼容旧接口：查询固件版本升级列表。
     *
     * <p>旧接口路径为 api/lockFirmware/list，查询条件为 deviceModel + status=1，
     * 返回结构为 code/message/result/type/extras/time。</p>
     *
     * <p>在当前管理后台 Controller 下，实际访问地址为：
     * /admin-api/hotel/version/api/lockFirmware/list?deviceModel=xxx</p>
     */
    @GetMapping({"/api/lockFirmware/list", "/lockFirmware/list"})
    @Operation(summary = "兼容旧接口 - 查询固件版本升级列表")
    @Parameter(name = "deviceModel", description = "硬件型号", required = true)
    @PermitAll
    public VersionResultResponse<List<VersionRespVO>> getLockFirmwareList(
            @RequestParam(value = "deviceModel") @NotBlank(message = "硬件型号不能为空") String deviceModel) {
        List<VersionDO> versionList = versionService.getEnabledVersionListByDeviceModel(deviceModel);
        return VersionResultResponse.success(BeanUtils.toBean(versionList, VersionRespVO.class));
    }

}