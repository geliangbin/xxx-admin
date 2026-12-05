package com.nexloko.lkl.module.hotel.controller.admin.roomdevicebind;

import com.nexloko.lkl.module.hotel.service.roomdevicebind.RoomDeviceBindService;
import com.nexloko.lkl.module.hotel.service.roomdevicebind.GatewayEmergencyUnbindService;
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

import com.nexloko.lkl.module.hotel.controller.admin.roomdevicebind.vo.*;
import com.nexloko.lkl.module.hotel.dal.dataobject.roomdevicebind.RoomDeviceBindDO;

@Tag(name = "管理后台 - 房间设备当前绑定")
@RestController
@RequestMapping("/hotel/room-device-bind")
@Validated
public class RoomDeviceBindController {

    @Resource
    private RoomDeviceBindService roomDeviceBindService;

    @Resource
    private GatewayEmergencyUnbindService emergencyUnbindService;

    @PostMapping("/create")
    @Operation(summary = "创建房间设备当前绑定")
    @PreAuthorize("@ss.hasPermission('hotel:room-device-bind:create')")
    public CommonResult<Long> createRoomDeviceBind(@Valid @RequestBody RoomDeviceBindSaveReqVO createReqVO) {
        return success(roomDeviceBindService.createRoomDeviceBind(createReqVO));
    }

    @PutMapping("/update")
    @Operation(summary = "更新房间设备当前绑定")
    @PreAuthorize("@ss.hasPermission('hotel:room-device-bind:update')")
    public CommonResult<Boolean> updateRoomDeviceBind(@Valid @RequestBody RoomDeviceBindSaveReqVO updateReqVO) {
        roomDeviceBindService.updateRoomDeviceBind(updateReqVO);
        return success(true);
    }

    @DeleteMapping("/delete")
    @Operation(summary = "删除房间设备当前绑定")
    @Parameter(name = "id", description = "编号", required = true)
    @PreAuthorize("@ss.hasPermission('hotel:room-device-bind:delete')")
    public CommonResult<Boolean> deleteRoomDeviceBind(@RequestParam("id") Long id) {
        roomDeviceBindService.deleteRoomDeviceBind(id);
        return success(true);
    }

    @DeleteMapping("/delete-list")
    @Parameter(name = "ids", description = "编号", required = true)
    @Operation(summary = "批量删除房间设备当前绑定")
                @PreAuthorize("@ss.hasPermission('hotel:room-device-bind:delete')")
    public CommonResult<Boolean> deleteRoomDeviceBindList(@RequestParam("ids") List<Long> ids) {
        roomDeviceBindService.deleteRoomDeviceBindListByIds(ids);
        return success(true);
    }

    @GetMapping("/get")
    @Operation(summary = "获得房间设备当前绑定")
    @Parameter(name = "id", description = "编号", required = true, example = "1024")
    @PreAuthorize("@ss.hasPermission('hotel:room-device-bind:query')")
    public CommonResult<RoomDeviceBindRespVO> getRoomDeviceBind(@RequestParam("id") Long id) {
        RoomDeviceBindDO roomDeviceBind = roomDeviceBindService.getRoomDeviceBind(id);
        return success(BeanUtils.toBean(roomDeviceBind, RoomDeviceBindRespVO.class));
    }

    @GetMapping("/page")
    @Operation(summary = "获得房间设备当前绑定分页")
    @PreAuthorize("@ss.hasPermission('hotel:room-device-bind:query')")
    public CommonResult<PageResult<RoomDeviceBindRespVO>> getRoomDeviceBindPage(@Valid RoomDeviceBindPageReqVO pageReqVO) {
        PageResult<RoomDeviceBindDO> pageResult = roomDeviceBindService.getRoomDeviceBindPage(pageReqVO);
        return success(BeanUtils.toBean(pageResult, RoomDeviceBindRespVO.class));
    }

    @GetMapping("/export-excel")
    @Operation(summary = "导出房间设备当前绑定 Excel")
    @PreAuthorize("@ss.hasPermission('hotel:room-device-bind:export')")
    @ApiAccessLog(operateType = EXPORT)
    public void exportRoomDeviceBindExcel(@Valid RoomDeviceBindPageReqVO pageReqVO,
              HttpServletResponse response) throws IOException {
        pageReqVO.setPageSize(PageParam.PAGE_SIZE_NONE);
        List<RoomDeviceBindDO> list = roomDeviceBindService.getRoomDeviceBindPage(pageReqVO).getList();
        // 导出 Excel
        ExcelUtils.write(response, "房间设备当前绑定.xls", "数据", RoomDeviceBindRespVO.class,
                        BeanUtils.toBean(list, RoomDeviceBindRespVO.class));
    }

    /** Preview platform-only impact; requires separate operation permission. */
    @GetMapping("/gateway-emergency-unbind-preview")
    @Operation(summary = "预览无需设备在线的网关平台解绑影响范围")
    @PreAuthorize("@ss.hasPermission('hotel:room:force-unbind')")
    public CommonResult<Map<String, Object>> gatewayEmergencyUnbindPreview(
            @RequestParam("storeId") Long storeId,
            @RequestParam("gatewayDeviceId") Long gatewayDeviceId,
            @RequestParam("mode") String mode,
            @RequestParam(value = "childDeviceId", required = false) Long childDeviceId,
            @RequestParam(value = "roomId", required = false) Long roomId,
            @RequestParam(value = "positionBindId", required = false) Long positionBindId) {
        return success(emergencyUnbindService.preview(storeId, gatewayDeviceId, mode, childDeviceId, roomId, positionBindId));
    }

    @PostMapping("/gateway-emergency-unbind")
    @Operation(summary = "强制解除网关平台关系，不发送MQTT，不要求在线")
    @PreAuthorize("@ss.hasPermission('hotel:room:force-unbind')")
    public CommonResult<Map<String, Object>> gatewayEmergencyUnbind(
            @Valid @RequestBody GatewayEmergencyUnbindReqVO reqVO) {
        return success(emergencyUnbindService.execute(reqVO));
    }

    @PutMapping("/bind-device")
    @Operation(summary = "房间绑定设备")
    @PreAuthorize("@ss.hasPermission('hotel:room:update')")
    public CommonResult<Boolean> bindDevice(@Valid @RequestBody RoomBindDeviceReqVO reqVO) {
        roomDeviceBindService.bindDevice(reqVO);
        return success(true);
    }

    @PutMapping("/unbind-device")
    @Operation(summary = "房间解绑设备")
    @PreAuthorize("@ss.hasPermission('hotel:room:update')")
    public CommonResult<Boolean> unbindDevice(@Valid @RequestBody RoomUnbindDeviceReqVO reqVO) {
        roomDeviceBindService.unbindDevice(reqVO);
        return success(true);
    }

    @GetMapping("/device-bind-list")
    @Operation(summary = "查询房间设备绑定列表")
    @PreAuthorize("@ss.hasPermission('hotel:room:query')")
    public CommonResult<List<RoomDeviceBindInfoRespVO>> getRoomDeviceBindList(
            @RequestParam("storeId") Long storeId,
            @RequestParam("roomId") Long roomId) {
        return success(roomDeviceBindService.getRoomDeviceBindList(storeId, roomId));
    }

}