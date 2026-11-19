package com.nexloko.lkl.module.hotel.controller.admin.device;

import org.springframework.web.bind.annotation.*;
import javax.annotation.Resource;
import org.springframework.validation.annotation.Validated;
import org.springframework.security.access.prepost.PreAuthorize;
import io.swagger.v3.oas.annotations.tags.Tag;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.Operation;

import javax.validation.*;
import javax.servlet.http.*;
import java.util.*;
import java.util.stream.Collectors;
import java.io.IOException;

import com.nexloko.lkl.framework.common.pojo.PageParam;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.common.pojo.CommonResult;
import com.nexloko.lkl.framework.common.util.object.BeanUtils;
import static com.nexloko.lkl.framework.common.pojo.CommonResult.success;

import com.nexloko.lkl.framework.excel.core.util.ExcelUtils;

import com.nexloko.lkl.framework.apilog.core.annotation.ApiAccessLog;
import static com.nexloko.lkl.framework.apilog.core.enums.OperateTypeEnum.*;

import com.nexloko.lkl.module.hotel.controller.admin.device.vo.*;
import com.nexloko.lkl.module.hotel.controller.admin.room.vo.RoomBindDeviceReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.room.vo.RoomUnbindDeviceReqVO;
import com.nexloko.lkl.module.hotel.controller.app.device.vo.DeviceBindOptionRespVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.device.DeviceDO;
import com.nexloko.lkl.module.hotel.enums.DeviceTypeEnum;
import com.nexloko.lkl.module.hotel.service.device.DeviceService;
import com.nexloko.lkl.module.hotel.service.log.LockBroadcastReadService;
import com.nexloko.lkl.module.hotel.service.log.LockBroadcastReadService.Observation;
import com.nexloko.lkl.module.hotel.service.room.RoomService;

@Tag(name = "管理后台 - 设备管理")
@RestController
@RequestMapping("/hotel/device")
@Validated
public class DeviceController {

    @Resource
    private DeviceService deviceService;

    @Resource
    private LockBroadcastReadService lockBroadcastReadService;

    @Resource
    private RoomService roomService;

    @PostMapping("/create")
    @Operation(summary = "创建设备管理")
    @PreAuthorize("@ss.hasPermission('hotel:device:create')")
    public CommonResult<Long> createDevice(@Valid @RequestBody DeviceSaveReqVO createReqVO) {
        return success(deviceService.createDevice(createReqVO));
    }

    @PutMapping("/update")
    @Operation(summary = "更新设备管理")
    @PreAuthorize("@ss.hasPermission('hotel:device:update')")
    public CommonResult<Boolean> updateDevice(@Valid @RequestBody DeviceSaveReqVO updateReqVO) {
        deviceService.updateDevice(updateReqVO);
        return success(true);
    }

    @DeleteMapping("/delete")
    @Operation(summary = "删除设备管理")
    @Parameter(name = "id", description = "编号", required = true)
    @PreAuthorize("@ss.hasPermission('hotel:device:delete')")
    public CommonResult<Boolean> deleteDevice(@RequestParam("id") Long id) {
        deviceService.deleteDevice(id);
        return success(true);
    }

    @DeleteMapping("/delete-list")
    @Parameter(name = "ids", description = "编号", required = true)
    @Operation(summary = "批量删除设备管理")
                @PreAuthorize("@ss.hasPermission('hotel:device:delete')")
    public CommonResult<Boolean> deleteDeviceList(@RequestParam("ids") List<Long> ids) {
        deviceService.deleteDeviceListByIds(ids);
        return success(true);
    }

    @GetMapping("/get")
    @Operation(summary = "获得设备管理")
    @Parameter(name = "id", description = "编号", required = true, example = "1024")
    @PreAuthorize("@ss.hasPermission('hotel:device:query')")
    public CommonResult<DeviceRespVO> getDevice(@RequestParam("id") Long id) {
        DeviceDO device = deviceService.getDevice(id);
        Observation latest = device == null ? null
                : lockBroadcastReadService.latestForDevices(List.of(device), null).get(device.getId());
        return success(toDeviceResponse(device, latest));
    }

    @GetMapping("/page")
    @Operation(summary = "获得设备管理分页")
    @PreAuthorize("@ss.hasPermission('hotel:device:query')")
    public CommonResult<PageResult<DeviceRespVO>> getDevicePage(@Valid DevicePageReqVO pageReqVO) {
        PageResult<DeviceDO> pageResult = deviceService.getDevicePage(pageReqVO);
        var latest = lockBroadcastReadService.latestForDevices(pageResult.getList(), pageReqVO.getStoreId());
        List<DeviceRespVO> devices = pageResult.getList().stream()
                .map(device -> toDeviceResponse(device, latest.get(device.getId()))).collect(Collectors.toList());
        return success(new PageResult<>(devices, pageResult.getTotal()));
    }

    private DeviceRespVO toDeviceResponse(DeviceDO device, Observation latest) {
        DeviceRespVO response = BeanUtils.toBean(device, DeviceRespVO.class);
        if (device != null && DeviceTypeEnum.isDoorLock(device.getDeviceType())) {
            response.setLastBroadcastTime(latest == null ? null : latest.observedAt());
            if (latest != null) {
                response.setLastBroadcast(latest.rawHex());
                response.setProtocolVersion(latest.protocol());
                response.setHardwareVersion(latest.hardware());
                response.setFirmwareVersion(latest.firmware());
                response.setPower(latest.power());
            }
        }
        return response;
    }


    @GetMapping("/option-list")
    @Operation(summary = "查询设备下拉列表")
    // 房号管理页需要读取门锁 MAC 下拉；只给房间管理权限的普通用户不一定拥有设备管理菜单权限。
    // 因此设备管理查询、房间查询/新增/修改任意一个权限满足即可读取下拉数据。
    @PreAuthorize("@ss.hasAnyPermissions('hotel:device:query', 'hotel:room:query', 'hotel:room:create', 'hotel:room:update')")
    public CommonResult<List<DeviceRespVO>> getDeviceOptionList(@Valid DevicePageReqVO pageReqVO) {
        pageReqVO.setPageSize(PageParam.PAGE_SIZE_NONE);
        List<DeviceDO> list = deviceService.getDevicePage(pageReqVO).getList();
        return success(BeanUtils.toBean(list, DeviceRespVO.class));
    }

    @GetMapping("/available-list")
    @Operation(summary = "查询可绑定设备下拉列表")
    // 房号管理页绑定/换绑门锁时需要读取可绑定设备；不能强制要求用户拥有设备管理菜单权限。
    @PreAuthorize("@ss.hasAnyPermissions('hotel:device:query', 'hotel:room:query', 'hotel:room:create', 'hotel:room:update')")
    public CommonResult<List<DeviceRespVO>> getAvailableDeviceList(@Valid DevicePageReqVO pageReqVO) {
        // 这里不能再简单设置 bindStatus = 0 后查 h_device。
        // 真正是否可绑定，要以 h_room_device_bind 当前有效绑定关系为准；
        // 否则 h_device.bind_status 为 NULL / 历史脏数据时，弹窗会查不到可绑定设备。
        pageReqVO.setBindStatus(null);
        pageReqVO.setPageSize(PageParam.PAGE_SIZE_NONE);
        List<DeviceDO> list = deviceService.getAvailableDeviceList(pageReqVO);
        return success(BeanUtils.toBean(list, DeviceRespVO.class));
    }

    @PostMapping("/bind")
    @Operation(summary = "房间绑定设备")
    @PreAuthorize("@ss.hasAnyPermissions('hotel:room:update', 'hotel:room:create')")
    public CommonResult<Boolean> bindDevice(@Valid @RequestBody RoomBindDeviceReqVO reqVO) {
        roomService.bindDeviceNew(reqVO);
        return success(true);
    }

    @PostMapping("/unbind")
    @Operation(summary = "房间解绑设备")
    @PreAuthorize("@ss.hasAnyPermissions('hotel:room:update', 'hotel:room:create')")
    public CommonResult<Boolean> unbindDevice(@Valid @RequestBody RoomUnbindDeviceReqVO reqVO) {
        roomService.unbindDeviceNew(reqVO);
        return success(true);
    }

    @GetMapping("/bind-option-list")
    @Operation(summary = "查询设备绑定选项列表（可绑定 + 已绑定）")
    // 设备统计页绑定/换绑门锁时需要读取设备绑定选项；只给房间管理权限的用户不一定拥有设备管理菜单权限。
    @PreAuthorize("@ss.hasAnyPermissions('hotel:device:query', 'hotel:room:query', 'hotel:room:create', 'hotel:room:update')")
    public CommonResult<DeviceBindOptionRespVO> getDeviceBindOptionList(@Valid DevicePageReqVO pageReqVO) {
        return success(deviceService.getDeviceBindOptionList(pageReqVO));
    }

    @GetMapping("/export-excel")
    @Operation(summary = "导出设备管理 Excel")
    @PreAuthorize("@ss.hasPermission('hotel:device:export')")
    @ApiAccessLog(operateType = EXPORT)
    public void exportDeviceExcel(@Valid DevicePageReqVO pageReqVO,
              HttpServletResponse response) throws IOException {
        pageReqVO.setPageSize(PageParam.PAGE_SIZE_NONE);
        List<DeviceDO> list = deviceService.getDevicePage(pageReqVO).getList();
        // 导出 Excel
        ExcelUtils.write(response, "设备管理.xls", "数据", DeviceRespVO.class,
                        BeanUtils.toBean(list, DeviceRespVO.class));
    }

}
