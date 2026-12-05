package com.nexloko.lkl.module.hotel.controller.admin.beancomm;

import com.nexloko.lkl.framework.apilog.core.annotation.ApiAccessLog;
import com.nexloko.lkl.framework.common.pojo.CommonResult;
import com.nexloko.lkl.module.hotel.controller.admin.beancomm.vo.BeancommDeviceControlReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.beancomm.vo.BeancommDoorLockPassthroughReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.beancomm.vo.BeancommDevicePassthroughReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.beancomm.vo.BeancommPlugCardControlReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.beancomm.vo.BeancommRemoteControlRespVO;
import com.nexloko.lkl.module.hotel.controller.admin.beancomm.vo.BeancommRoomDeviceRespVO;
import com.nexloko.lkl.module.hotel.service.beancomm.BeancommOpenService;
import com.nexloko.lkl.module.hotel.service.beancomm.BeancommSyncService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.Parameters;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import javax.annotation.Resource;
import javax.validation.Valid;
import java.util.List;

import static com.nexloko.lkl.framework.apilog.core.enums.OperateTypeEnum.UPDATE;
import static com.nexloko.lkl.framework.common.pojo.CommonResult.success;

@Tag(name = "管理后台 - 翼数开放平台设备控制")
@RestController
@RequestMapping("/hotel/beancomm")
@Validated
public class BeancommDeviceController {

    @Resource
    private BeancommOpenService beancommOpenService;
    @Resource
    private BeancommSyncService beancommSyncService;

    @GetMapping("/room-devices")
    @Operation(summary = "查询房间翼数设备", description = "返回当前房间已同步的全部翼数设备；无 MAC 的设备不会入库和展示")
    @Parameters({
            @Parameter(name = "storeId", description = "门店ID", required = true),
            @Parameter(name = "roomId", description = "房间ID", required = true),
            @Parameter(name = "refreshStatus", description = "是否实时刷新状态")
    })
    @PreAuthorize("@ss.hasPermission('hotel:room:query')")
    public CommonResult<List<BeancommRoomDeviceRespVO>> listRoomDevices(@RequestParam("storeId") Long storeId,
                                                                        @RequestParam("roomId") Long roomId,
                                                                        @RequestParam(value = "refreshStatus", required = false) Boolean refreshStatus) {
        return success(beancommSyncService.listRoomDevices(storeId, roomId, refreshStatus));
    }

    @PostMapping("/device/control")
    @Operation(summary = "通用控制翼数设备", description = "支持开关、灯光、窗帘、温控器、插卡取电等文档明确支持的 action")
    @PreAuthorize("@ss.hasPermission('hotel:room:update')")
    @ApiAccessLog(operateType = UPDATE)
    public CommonResult<BeancommRemoteControlRespVO> controlDevice(@Valid @RequestBody BeancommDeviceControlReqVO reqVO) {
        return success(beancommOpenService.controlDevice(reqVO));
    }


    @PostMapping("/door-lock/passthrough-control")
    @Operation(summary = "门锁透传开门", description = "通过翼数 /room/control action=passthrough 下发 payload.data；默认每次动态生成 10B A4 普通开门(0x0D)/应急开门(0x0E)指令。")
    @PreAuthorize("@ss.hasPermission('hotel:room:update')")
    @ApiAccessLog(operateType = UPDATE)
    public CommonResult<BeancommRemoteControlRespVO> controlDoorLockPassthrough(@Valid @RequestBody BeancommDoorLockPassthroughReqVO reqVO) {
        return success(beancommOpenService.controlDoorLockPassthrough(reqVO));
    }

    @PostMapping("/device/passthrough-control")
    @Operation(summary = "插卡取电/干接点透传开门", description = "现阶段针对插卡取电/干接点设备执行 /room/control action=passthrough；后端自动生成 10B A4 普通开门(0x0D)/应急开门(0x0E)指令作为 payload.data，不需要前端手动输入 HEX；透传关门已隐藏且不再下发；日志只通过 log.info 打到控制台，不写入 MongoDB。")
    @PreAuthorize("@ss.hasPermission('hotel:room:update')")
    public CommonResult<BeancommRemoteControlRespVO> controlDevicePassthrough(@Valid @RequestBody BeancommDevicePassthroughReqVO reqVO) {
        return success(beancommOpenService.controlDevicePassthrough(reqVO));
    }

    @GetMapping("/device/status")
    @Operation(summary = "查询指定翼数设备状态")
    @PreAuthorize("@ss.hasPermission('hotel:room:query')")
    public CommonResult<BeancommRemoteControlRespVO> getDeviceStatus(@RequestParam("storeId") Long storeId,
                                                                     @RequestParam("roomId") Long roomId,
                                                                     @RequestParam("bindId") Long bindId,
                                                                     @RequestParam(value = "orderId", required = false) Long orderId) {
        return success(beancommOpenService.getDeviceStatus(storeId, roomId, bindId, orderId));
    }

    @PostMapping("/plug-card/control")
    @Operation(summary = "远程控制插卡取电", description = "兼容旧接口：true=通电，false=断电。")
    @PreAuthorize("@ss.hasPermission('hotel:room:update')")
    @ApiAccessLog(operateType = UPDATE)
    public CommonResult<BeancommRemoteControlRespVO> controlPlugCard(@Valid @RequestBody BeancommPlugCardControlReqVO reqVO) {
        return success(beancommOpenService.controlPlugCard(reqVO));
    }

    @GetMapping("/plug-card/status")
    @Operation(summary = "查询插卡取电状态")
    @Parameters({
            @Parameter(name = "storeId", description = "门店ID", required = true),
            @Parameter(name = "roomId", description = "房间ID", required = true),
            @Parameter(name = "orderId", description = "入住单ID"),
            @Parameter(name = "positionNo", description = "第几个取电开关，默认1")
    })
    @PreAuthorize("@ss.hasPermission('hotel:room:query')")
    public CommonResult<BeancommRemoteControlRespVO> getPlugCardStatus(@RequestParam("storeId") Long storeId,
                                                                       @RequestParam("roomId") Long roomId,
                                                                       @RequestParam(value = "orderId", required = false) Long orderId,
                                                                       @RequestParam(value = "positionNo", required = false) Integer positionNo) {
        return success(beancommOpenService.getPlugCardStatus(storeId, roomId, orderId, positionNo));
    }
}
