package com.nexloko.lkl.module.hotel.controller.app.device;

import com.nexloko.lkl.framework.common.pojo.CommonResult;
import com.nexloko.lkl.framework.common.pojo.PageParam;
import com.nexloko.lkl.framework.common.util.object.BeanUtils;
import com.nexloko.lkl.module.hotel.controller.admin.device.vo.DevicePageReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.device.vo.DeviceRespVO;
import com.nexloko.lkl.module.hotel.controller.admin.room.vo.RoomBindDeviceReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.room.vo.RoomDeviceBindInfoRespVO;
import com.nexloko.lkl.module.hotel.controller.admin.room.vo.RoomUnbindDeviceReqVO;
import com.nexloko.lkl.module.hotel.controller.app.device.vo.*;
import com.nexloko.lkl.module.hotel.dal.dataobject.device.DeviceDO;
import com.nexloko.lkl.module.hotel.service.device.DeviceService;
import com.nexloko.lkl.module.hotel.service.room.RoomService;
import com.nexloko.lkl.module.hotel.service.roomdevicebind.RoomDeviceBindService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import cn.hutool.core.util.StrUtil;
import com.nexloko.lkl.module.hotel.service.version.VersionService;
import java.util.Collections;
import java.util.Map;

import javax.annotation.Resource;
import javax.validation.Valid;
import javax.validation.constraints.NotBlank;
import java.util.List;

import static com.nexloko.lkl.framework.common.pojo.CommonResult.success;


@Tag(name = "企业端 - 房间设备")
@RestController
@RequestMapping("/hotel/device")
@Validated
@Slf4j
public class AppRoomDeviceController {

    @Resource
    private RoomDeviceBindService roomDeviceBindService;

    @Resource
    private RoomService roomService;

    @Resource
    private DeviceService deviceService;

    @Resource
    private VersionService versionService;

    @Resource
    private com.nexloko.lkl.module.hotel.service.device.DeviceBatchBindService deviceBatchBindService;

    @GetMapping("/lock/detail")
    @Operation(summary = "获取门锁详情")
    public CommonResult<AppLockDetailRespVO> getLockDetail(@Valid AppLockDetailReqVO reqVO) {
        return success(roomDeviceBindService.getLockDetail(reqVO.getStoreId(), reqVO.getRoomId()));
    }

    @GetMapping("/detail")
    @Operation(summary = "获取设备详情")
    public CommonResult<AppLockDetailRespVO> getDeviceDetail(@Valid AppDeviceDetailReqVO reqVO) {
        return success(roomDeviceBindService.getDeviceDetail(reqVO.getStoreId(), reqVO.getRoomId(), reqVO.getDeviceType(), reqVO.getSubType()));
    }


    @PostMapping("/bind")
    @Operation(summary = "房间绑定设备")
    public CommonResult<Boolean> bindDevice(@Valid @RequestBody RoomBindDeviceReqVO reqVO) {
        roomService.bindDeviceNew(reqVO);
        return success(true);
    }

    @PostMapping("/batch-bind/check")
    @Operation(summary = "小程序拍照批量绑定前检查MAC状态（含换绑权限）")
    public CommonResult<DeviceBatchBindRespVO> checkBatchBindDevice(
            @Valid @RequestBody DeviceBatchBindReqVO reqVO) {
        return success(deviceBatchBindService.checkBind(reqVO));
    }

    @PostMapping("/batch-bind")
    @Operation(summary = "小程序拍照识别MAC批量绑定（已绑定且有权限时允许确认后换绑）")
    public CommonResult<DeviceBatchBindRespVO> batchBindDevice(
            @Valid @RequestBody DeviceBatchBindReqVO reqVO) {
        return success(deviceBatchBindService.batchBind(reqVO));
    }

    @PostMapping("/unbind")
    @Operation(summary = "房间解绑设备")
    public CommonResult<Boolean> unbindDevice(@Valid @RequestBody RoomUnbindDeviceReqVO reqVO) {
        roomService.unbindDeviceNew(reqVO);
        return success(true);
    }

    @PostMapping("/rebind")
    @Operation(summary = "房间换绑设备（先解绑当前房间设备再绑定目标）")
    public CommonResult<Boolean> rebindDevice(@Valid @RequestBody RoomBindDeviceReqVO reqVO) {
        roomService.rebindDeviceNew(reqVO);
        return success(true);
    }


    @GetMapping("/get-by-mac")
    @Operation(summary = "根据设备MAC全局查询已绑定房间")
    @Parameter(name = "deviceMac", description = "设备MAC / 门锁MAC", required = true, example = "C51EFC2C8902")
    public CommonResult<RoomDeviceBindInfoRespVO> getByDeviceMac(
            @RequestParam("deviceMac") @NotBlank(message = "设备MAC不能为空") String deviceMac) {
        return success(roomService.getDeviceBindInfoByDeviceId(deviceMac));
    }

    @GetMapping("/available-list")
    @Operation(summary = "查询可绑定设备下拉列表")
    // 房号管理页绑定/换绑门锁时需要读取可绑定设备；不能强制要求用户拥有设备管理菜单权限。
//    @PreAuthorize("@ss.hasAnyPermissions('hotel:device:query', 'hotel:room:query', 'hotel:room:create', 'hotel:room:update')")
    public CommonResult<List<DeviceRespVO>> getAvailableDeviceList(@Valid DevicePageReqVO pageReqVO) {
        // 这里不能再简单设置 bindStatus = 0 后查 h_device。
        // 真正是否可绑定，要以 h_room_device_bind 当前有效绑定关系为准；
        // 否则 h_device.bind_status 为 NULL / 历史脏数据时，弹窗会查不到可绑定设备。
        pageReqVO.setBindStatus(null);
        pageReqVO.setPageSize(PageParam.PAGE_SIZE_NONE);
        List<DeviceDO> list = deviceService.getAvailableDeviceList(pageReqVO);
        return success(BeanUtils.toBean(list, DeviceRespVO.class));
    }

    @GetMapping("/option-list")
    @Operation(summary = "查询设备下拉列表")
    public CommonResult<List<DeviceRespVO>> getDeviceOptionList(@Valid DevicePageReqVO pageReqVO) {
        pageReqVO.setPageSize(PageParam.PAGE_SIZE_NONE);
        List<DeviceDO> list = deviceService.getDevicePage(pageReqVO).getList();
        return success(BeanUtils.toBean(list, DeviceRespVO.class));
    }

    /**
     * 设备绑定（搜索）
     * @param pageReqVO
     * @return
     */
    @GetMapping("/bind-option-list")
    @Operation(summary = "查询设备绑定选项列表（可绑定 + 已绑定）")
//    @PreAuthorize("@ss.hasAnyPermissions('hotel:device:query', 'hotel:room:query', 'hotel:room:create', 'hotel:room:update')")
    //todo  设备标识模糊匹配问题
    public CommonResult<DeviceBindOptionRespVO> getDeviceBindOptionList(@Valid DevicePageReqVO pageReqVO) {
        return success(deviceService.getDeviceBindOptionList(pageReqVO));
    }

    /**
     * 获取设备型号
     * @param reqVO
     * @return
     */
    @GetMapping("/lock-model")
    @Operation(summary = "获取设备门锁型号")
    public CommonResult<AppDeviceModelRespVO> getDeviceModel(@Valid AppDeviceModelReqVO reqVO) {
        return success(deviceService.getDeviceModelByMac(reqVO.getStoreId(), reqVO.getDeviceMac(), reqVO.getDeviceType()));
    }

    @GetMapping("/latest-firmware")
    @Operation(summary = "根据设备MAC获取最新固件版本")
    @Parameter(name = "deviceMac", description = "设备MAC", required = true, example = "C51EFC2C8902")
    public CommonResult<Map<String, String>> getLatestFirmwareVersion(
            @RequestParam("deviceMac") @NotBlank(message = "设备MAC不能为空") String deviceMac) {
        // Unknown and invisible devices produce the same response.
        DeviceDO device = deviceService.getDeviceByMac(deviceMac);
        if (device == null) {
            return success(Collections.singletonMap("version", null));
        }
        String hardwareVersion = device.getHardwareVersion();
        if (StrUtil.isBlank(hardwareVersion)) {
            return success(Collections.singletonMap("version", null));
        }
        // 2. 到 version 表按 deviceModel=hardwareVersion 找最新 release 的 version
        String latestVersion = versionService.getLatestReleaseVersionByDeviceModel(hardwareVersion);
        return success(Collections.singletonMap("version", latestVersion));
    }

}
