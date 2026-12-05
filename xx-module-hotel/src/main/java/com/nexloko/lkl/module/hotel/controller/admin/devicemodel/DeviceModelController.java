package com.nexloko.lkl.module.hotel.controller.admin.devicemodel;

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

import com.nexloko.lkl.module.hotel.controller.admin.devicemodel.vo.*;
import com.nexloko.lkl.module.hotel.dal.dataobject.devicemodel.DeviceModelDO;
import com.nexloko.lkl.module.hotel.service.devicemodel.DeviceModelService;

@Tag(name = "管理后台 - 设备型号")
@RestController
@RequestMapping("/hotel/device-model")
@Validated
public class DeviceModelController {

    @Resource
    private DeviceModelService deviceModelService;

    @PostMapping("/create")
    @Operation(summary = "创建设备型号")
    @PreAuthorize("@ss.hasPermission('hotel:device-model:create')")
    public CommonResult<Long> createDeviceModel(@Valid @RequestBody DeviceModelSaveReqVO createReqVO) {
        return success(deviceModelService.createDeviceModel(createReqVO));
    }

    @PutMapping("/update")
    @Operation(summary = "更新设备型号")
    @PreAuthorize("@ss.hasPermission('hotel:device-model:update')")
    public CommonResult<Boolean> updateDeviceModel(@Valid @RequestBody DeviceModelSaveReqVO updateReqVO) {
        deviceModelService.updateDeviceModel(updateReqVO);
        return success(true);
    }

    @DeleteMapping("/delete")
    @Operation(summary = "删除设备型号")
    @Parameter(name = "id", description = "编号", required = true)
    @PreAuthorize("@ss.hasPermission('hotel:device-model:delete')")
    public CommonResult<Boolean> deleteDeviceModel(@RequestParam("id") Long id) {
        deviceModelService.deleteDeviceModel(id);
        return success(true);
    }

    @DeleteMapping("/delete-list")
    @Parameter(name = "ids", description = "编号", required = true)
    @Operation(summary = "批量删除设备型号")
                @PreAuthorize("@ss.hasPermission('hotel:device-model:delete')")
    public CommonResult<Boolean> deleteDeviceModelList(@RequestParam("ids") List<Long> ids) {
        deviceModelService.deleteDeviceModelListByIds(ids);
        return success(true);
    }

    @GetMapping("/get")
    @Operation(summary = "获得设备型号")
    @Parameter(name = "id", description = "编号", required = true, example = "1024")
    @PreAuthorize("@ss.hasPermission('hotel:device-model:query')")
    public CommonResult<DeviceModelRespVO> getDeviceModel(@RequestParam("id") Long id) {
        DeviceModelDO deviceModel = deviceModelService.getDeviceModel(id);
        return success(BeanUtils.toBean(deviceModel, DeviceModelRespVO.class));
    }

    @GetMapping("/page")
    @Operation(summary = "获得设备型号分页")
    @PreAuthorize("@ss.hasPermission('hotel:device-model:query')")
    public CommonResult<PageResult<DeviceModelRespVO>> getDeviceModelPage(@Valid DeviceModelPageReqVO pageReqVO) {
        PageResult<DeviceModelDO> pageResult = deviceModelService.getDeviceModelPage(pageReqVO);
        return success(BeanUtils.toBean(pageResult, DeviceModelRespVO.class));
    }

    @GetMapping("/export-excel")
    @Operation(summary = "导出设备型号 Excel")
    @PreAuthorize("@ss.hasPermission('hotel:device-model:export')")
    @ApiAccessLog(operateType = EXPORT)
    public void exportDeviceModelExcel(@Valid DeviceModelPageReqVO pageReqVO,
              HttpServletResponse response) throws IOException {
        pageReqVO.setPageSize(PageParam.PAGE_SIZE_NONE);
        List<DeviceModelDO> list = deviceModelService.getDeviceModelPage(pageReqVO).getList();
        // 导出 Excel
        ExcelUtils.write(response, "设备型号.xls", "数据", DeviceModelRespVO.class,
                        BeanUtils.toBean(list, DeviceModelRespVO.class));
    }

}