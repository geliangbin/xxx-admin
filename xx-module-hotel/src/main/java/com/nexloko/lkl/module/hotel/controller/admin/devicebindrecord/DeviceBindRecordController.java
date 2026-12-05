package com.nexloko.lkl.module.hotel.controller.admin.devicebindrecord;

import com.nexloko.lkl.framework.apilog.core.annotation.ApiAccessLog;
import com.nexloko.lkl.framework.common.pojo.CommonResult;
import com.nexloko.lkl.framework.common.pojo.PageParam;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.common.util.object.BeanUtils;
import com.nexloko.lkl.framework.excel.core.util.ExcelUtils;
import com.nexloko.lkl.module.hotel.controller.admin.devicebindrecord.vo.DeviceBindRecordHistoryPageReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.devicebindrecord.vo.DeviceBindRecordPageReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.devicebindrecord.vo.DeviceBindRecordRespVO;
import com.nexloko.lkl.module.hotel.controller.admin.devicebindrecord.vo.DeviceBindRecordSaveReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.devicebindrecord.vo.DeviceBindRecordSummaryRespVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.devicebindrecord.DeviceBindRecordDO;
import com.nexloko.lkl.module.hotel.service.devicebindrecord.DeviceBindRecordService;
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

import static com.nexloko.lkl.framework.apilog.core.enums.OperateTypeEnum.EXPORT;
import static com.nexloko.lkl.framework.common.pojo.CommonResult.success;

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
    @PreAuthorize("@ss.hasAnyPermissions('hotel:device-bind-record:query','iot:device:query','hotel:device:query')")
    public CommonResult<DeviceBindRecordRespVO> getDeviceBindRecord(@RequestParam("id") Long id) {
        DeviceBindRecordDO record = deviceBindRecordService.getDeviceBindRecord(id);
        return success(BeanUtils.toBean(record, DeviceBindRecordRespVO.class));
    }

    /**
     * 原始动作级分页。保留兼容能力，不再作为“绑定记录”菜单外层列表的数据源。
     */
    @GetMapping("/page")
    @Operation(summary = "获得设备绑定动作分页（动作级，兼容接口）")
    @PreAuthorize("@ss.hasAnyPermissions('hotel:device-bind-record:query','iot:device:query','hotel:device:query')")
    public CommonResult<PageResult<DeviceBindRecordRespVO>> getDeviceBindRecordPage(
            @Valid DeviceBindRecordPageReqVO pageReqVO) {
        return success(deviceBindRecordService.getDeviceBindRecordPage(pageReqVO));
    }

    /**
     * 绑定记录菜单外层接口：一个设备 MAC 一行，只汇总 ROOM 设备流转。
     */
    @GetMapping("/device-summary-page")
    @Operation(summary = "获得设备流转汇总分页（一个 MAC 一行，仅 ROOM）")
    @PreAuthorize("@ss.hasAnyPermissions('hotel:device-bind-record:query','iot:device:query','hotel:device:query')")
    public CommonResult<PageResult<DeviceBindRecordSummaryRespVO>> getDeviceBindRecordSummaryPage(
            @Valid DeviceBindRecordPageReqVO pageReqVO) {
        return success(deviceBindRecordService.getDeviceBindRecordSummaryPage(pageReqVO));
    }

    /**
     * 当前设备 MAC 的门店/房间流转详情，仅 ROOM。
     */
    @GetMapping("/device-history-page")
    @Operation(summary = "获得单设备流转详情分页（仅 ROOM）")
    @PreAuthorize("@ss.hasAnyPermissions('hotel:device-bind-record:query','iot:device:query','hotel:device:query')")
    public CommonResult<PageResult<DeviceBindRecordRespVO>> getDeviceBindRecordHistoryPage(
            @Valid DeviceBindRecordHistoryPageReqVO pageReqVO) {
        return success(deviceBindRecordService.getDeviceBindRecordHistoryPage(pageReqVO));
    }

    /**
     * 选中网关作为父节点时，独立查询其绑定/解绑门锁或其它子设备的 GATEWAY 拓扑动作。
     */
    @GetMapping("/gateway-topology-history-page")
    @Operation(summary = "获得网关-子设备独立绑定记录分页（仅 GATEWAY）")
    @PreAuthorize("@ss.hasAnyPermissions('hotel:device-bind-record:query','iot:device:query','hotel:device:query')")
    public CommonResult<PageResult<DeviceBindRecordRespVO>> getGatewayTopologyHistoryPage(
            @Valid DeviceBindRecordHistoryPageReqVO pageReqVO) {
        return success(deviceBindRecordService.getGatewayTopologyHistoryPage(pageReqVO));
    }

    @GetMapping("/export-excel")
    @Operation(summary = "导出设备绑定历史记录 Excel")
    @PreAuthorize("@ss.hasAnyPermissions('hotel:device-bind-record:export','iot:device:export','iot:device:query','hotel:device:query')")
    @ApiAccessLog(operateType = EXPORT)
    public void exportDeviceBindRecordExcel(@Valid DeviceBindRecordPageReqVO pageReqVO,
                                            HttpServletResponse response) throws IOException {
        pageReqVO.setPageSize(PageParam.PAGE_SIZE_NONE);
        List<DeviceBindRecordRespVO> list = deviceBindRecordService.getDeviceBindRecordPage(pageReqVO).getList();
        ExcelUtils.write(response, "设备绑定历史记录.xls", "数据", DeviceBindRecordRespVO.class, list);
    }
}
