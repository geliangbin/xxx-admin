package com.nexloko.lkl.module.hotel.controller.admin.devicebindrecord;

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

import com.nexloko.lkl.module.hotel.controller.admin.devicebindrecord.vo.*;
import com.nexloko.lkl.module.hotel.dal.dataobject.devicebindrecord.DeviceBindRecordDO;
import com.nexloko.lkl.module.hotel.service.devicebindrecord.DeviceBindRecordService;

@Tag(name = "管理后台 - 设备绑定历史记录")
@RestController
@RequestMapping("/hotel/device-bind-record")
@Validated
public class DeviceBindRecordController {

    @Resource
    private DeviceBindRecordService deviceBindRecordService;

    @PostMapping("/create")
    @Operation(summary = "创建设备绑定历史记录")
    @PreAuthorize("@ss.hasPermission('hotel:device-bind-record:create')")
    public CommonResult<Long> createDeviceBindRecord(@Valid @RequestBody DeviceBindRecordSaveReqVO createReqVO) {
        return success(deviceBindRecordService.createDeviceBindRecord(createReqVO));
    }

    @PutMapping("/update")
    @Operation(summary = "更新设备绑定历史记录")
    @PreAuthorize("@ss.hasPermission('hotel:device-bind-record:update')")
    public CommonResult<Boolean> updateDeviceBindRecord(@Valid @RequestBody DeviceBindRecordSaveReqVO updateReqVO) {
        deviceBindRecordService.updateDeviceBindRecord(updateReqVO);
        return success(true);
    }

    @DeleteMapping("/delete")
    @Operation(summary = "删除设备绑定历史记录")
    @Parameter(name = "id", description = "编号", required = true)
    @PreAuthorize("@ss.hasPermission('hotel:device-bind-record:delete')")
    public CommonResult<Boolean> deleteDeviceBindRecord(@RequestParam("id") Long id) {
        deviceBindRecordService.deleteDeviceBindRecord(id);
        return success(true);
    }

    @DeleteMapping("/delete-list")
    @Parameter(name = "ids", description = "编号", required = true)
    @Operation(summary = "批量删除设备绑定历史记录")
                @PreAuthorize("@ss.hasPermission('hotel:device-bind-record:delete')")
    public CommonResult<Boolean> deleteDeviceBindRecordList(@RequestParam("ids") List<Long> ids) {
        deviceBindRecordService.deleteDeviceBindRecordListByIds(ids);
        return success(true);
    }

    @GetMapping("/get")
    @Operation(summary = "获得设备绑定历史记录")
    @Parameter(name = "id", description = "编号", required = true, example = "1024")
    @PreAuthorize("@ss.hasPermission('hotel:device-bind-record:query')")
    public CommonResult<DeviceBindRecordRespVO> getDeviceBindRecord(@RequestParam("id") Long id) {
        DeviceBindRecordDO deviceBindRecord = deviceBindRecordService.getDeviceBindRecord(id);
        return success(BeanUtils.toBean(deviceBindRecord, DeviceBindRecordRespVO.class));
    }

    @GetMapping("/page")
    @Operation(summary = "获得设备绑定历史记录分页")
    @PreAuthorize("@ss.hasPermission('hotel:device-bind-record:query')")
    public CommonResult<PageResult<DeviceBindRecordRespVO>> getDeviceBindRecordPage(@Valid DeviceBindRecordPageReqVO pageReqVO) {
        PageResult<DeviceBindRecordDO> pageResult = deviceBindRecordService.getDeviceBindRecordPage(pageReqVO);
        return success(BeanUtils.toBean(pageResult, DeviceBindRecordRespVO.class));
    }

    @GetMapping("/export-excel")
    @Operation(summary = "导出设备绑定历史记录 Excel")
    @PreAuthorize("@ss.hasPermission('hotel:device-bind-record:export')")
    @ApiAccessLog(operateType = EXPORT)
    public void exportDeviceBindRecordExcel(@Valid DeviceBindRecordPageReqVO pageReqVO,
              HttpServletResponse response) throws IOException {
        pageReqVO.setPageSize(PageParam.PAGE_SIZE_NONE);
        List<DeviceBindRecordDO> list = deviceBindRecordService.getDeviceBindRecordPage(pageReqVO).getList();
        // 导出 Excel
        ExcelUtils.write(response, "设备绑定历史记录.xls", "数据", DeviceBindRecordRespVO.class,
                        BeanUtils.toBean(list, DeviceBindRecordRespVO.class));
    }

}