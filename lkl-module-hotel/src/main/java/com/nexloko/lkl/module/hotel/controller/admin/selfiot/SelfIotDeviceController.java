package com.nexloko.lkl.module.hotel.controller.admin.selfiot;

import com.nexloko.lkl.framework.common.pojo.CommonResult;
import com.nexloko.lkl.module.hotel.controller.admin.selfiot.vo.*;
import com.nexloko.lkl.module.hotel.service.selfiot.SelfIotDeviceService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import javax.annotation.Resource;
import javax.validation.Valid;
import java.util.List;

import static com.nexloko.lkl.framework.common.pojo.CommonResult.success;

@Tag(name = "管理后台 - 自有IoT设备")
@RestController
@RequestMapping("/hotel/self-iot/device")
@Validated
public class SelfIotDeviceController {

    @Resource
    private SelfIotDeviceService selfIotDeviceService;

    @GetMapping("/room-devices")
    @Operation(summary = "查询房间自有设备", description = "替代翼数 room-devices：直接查我方 h_room_device_bind + 状态快照")
    @PreAuthorize("@ss.hasPermission('hotel:room:query')")
    public CommonResult<List<SelfIotRoomDeviceRespVO>> listRoomDevices(@RequestParam("storeId") Long storeId,
                                                                       @RequestParam("roomId") Long roomId) {
        return success(selfIotDeviceService.listRoomDevices(storeId, roomId));
    }

    @PostMapping("/bind")
    @Operation(summary = "绑定设备到房间")
    @PreAuthorize("@ss.hasPermission('hotel:room:update')")
    public CommonResult<SelfIotBindRespVO> bindDevice(@Valid @RequestBody SelfIotBindReqVO reqVO) {
        return success(selfIotDeviceService.bindDevice(reqVO));
    }

    @PostMapping("/unbind")
    @Operation(summary = "解绑设备")
    @PreAuthorize("@ss.hasPermission('hotel:room:update')")
    public CommonResult<Boolean> unbindDevice(@Valid @RequestBody SelfIotUnbindReqVO reqVO) {
        return success(selfIotDeviceService.unbindDevice(reqVO));
    }

    @PostMapping("/control")
    @Operation(summary = "控制设备", description = "后台生成命令任务并通过自有通道下发，不再调用翼数 /room/control")
    @PreAuthorize("@ss.hasPermission('hotel:room:update')")
    public CommonResult<SelfIotCommandRespVO> control(@Valid @RequestBody SelfIotControlReqVO reqVO) {
        return success(selfIotDeviceService.control(reqVO));
    }

    @GetMapping("/status")
    @Operation(summary = "查询设备状态快照")
    @Parameter(name = "bindId", description = "绑定ID", required = true)
    @PreAuthorize("@ss.hasPermission('hotel:room:query')")
    public CommonResult<SelfIotRoomDeviceRespVO> getStatus(@RequestParam("bindId") Long bindId) {
        return success(selfIotDeviceService.getStatus(bindId));
    }

    @PostMapping("/config/apply")
    @Operation(summary = "下发设备配置")
    @PreAuthorize("@ss.hasPermission('hotel:room:update')")
    public CommonResult<SelfIotCommandRespVO> applyConfig(@Valid @RequestBody SelfIotConfigApplyReqVO reqVO) {
        return success(selfIotDeviceService.applyConfig(reqVO));
    }

    @PostMapping("/mqtt-command")
    @Operation(summary = "动态下发MQTT二进制指令",
            description = "根据4B commandId+cmdType+cmdSubType+content自动组装50帧并发布到网关service Topic")
    @PreAuthorize("@ss.hasPermission('hotel:room:update')")
    public CommonResult<SelfIotMqttCommandRespVO> sendMqttCommand(
            @Valid @RequestBody SelfIotMqttCommandReqVO reqVO) {
        return success(selfIotDeviceService.sendMqttCommand(reqVO));
    }

    @PostMapping("/upgrade")
    @Operation(summary = "创建设备升级任务")
    @PreAuthorize("@ss.hasPermission('hotel:room:update')")
    public CommonResult<SelfIotOtaTaskRespVO> upgrade(@Valid @RequestBody SelfIotUpgradeReqVO reqVO) {
        return success(selfIotDeviceService.upgrade(reqVO));
    }
}
