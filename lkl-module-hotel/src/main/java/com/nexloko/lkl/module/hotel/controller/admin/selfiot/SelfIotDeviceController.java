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


    @GetMapping("/mqtt-commands")
    @Operation(summary = "查询网关最近MQTT下行命令",
            description = "直接查询h_self_iot_command正式命令记录，可按当前所选cmdType/cmdSubType筛选，返回真实0x50 Payload、发送时间、ACK与结果")
    @PreAuthorize("@ss.hasPermission('hotel:room:query')")
    public CommonResult<List<SelfIotMqttCommandHistoryRespVO>> listRecentMqttCommands(
            @RequestParam(value = "storeId", required = false) Long storeId,
            @RequestParam("gatewayMac") String gatewayMac,
            @RequestParam(value = "cmdType", required = false) String cmdType,
            @RequestParam(value = "cmdSubType", required = false) String cmdSubType,
            @RequestParam(value = "limit", defaultValue = "50") Integer limit) {
        return success(selfIotDeviceService.listRecentMqttCommands(storeId, gatewayMac, cmdType, cmdSubType, limit));
    }

    @GetMapping("/mqtt-events")
    @Operation(summary = "查询网关最近MQTT上行事件",
            description = "按网关MAC查询后台真实订阅并落库的0x51 event帧；storeId可选，省略时后台按当前账号门店权限自动过滤")
    @PreAuthorize("@ss.hasPermission('hotel:room:query')")
    public CommonResult<List<SelfIotMqttEventRespVO>> listRecentMqttEvents(
            @RequestParam(value = "storeId", required = false) Long storeId,
            @RequestParam("gatewayMac") String gatewayMac,
            @RequestParam(value = "logId", required = false) Long logId,
            @RequestParam(value = "afterId", required = false) Long afterId,
            @RequestParam(value = "limit", defaultValue = "50") Integer limit) {
        return success(selfIotDeviceService.listRecentMqttEvents(storeId, gatewayMac, logId, afterId, limit));
    }

    @PostMapping("/upgrade")
    @Operation(summary = "设备 OTA 升级", description = "按运行环境隔离固件：prod 只允许最终 release；dev/test/stage 只允许 test；当前阶段不创建 OTA 任务记录")
    @PreAuthorize("@ss.hasAnyPermissions('iot:device:update','hotel:device:update','hotel:room:update')")
    public CommonResult<SelfIotUpgradeRespVO> upgrade(@Valid @RequestBody SelfIotUpgradeReqVO reqVO) {
        return success(selfIotDeviceService.upgrade(reqVO));
    }


    @GetMapping("/upgrade/latest-firmware")
    @Operation(summary = "查询设备最新可升级固件",
            description = "prod 返回当前设备兼容的最终 release；非 prod 不暴露 release。固件兼容优先按 modelId，缺失时回退 protocolVersion + hardwareVersion")
    @PreAuthorize("@ss.hasAnyPermissions('iot:device:query','hotel:device:query','iot:device:update','hotel:device:update','hotel:room:update')")
    public CommonResult<SelfIotFirmwareOptionRespVO> getLatestReleaseFirmware(@RequestParam("deviceId") Long deviceId) {
        return success(selfIotDeviceService.getLatestReleaseFirmware(deviceId));
    }

    @GetMapping("/upgrade/firmware-options")
    @Operation(summary = "查询当前环境可升级固件",
            description = "prod 仅返回最终 release；dev/test/stage 等非生产环境返回全部兼容且启用的 test 固件")
    @PreAuthorize("@ss.hasAnyPermissions('iot:device:query','hotel:device:query','iot:device:update','hotel:device:update','hotel:room:update')")
    public CommonResult<List<SelfIotFirmwareOptionRespVO>> listUpgradeFirmwareOptions(@RequestParam("deviceId") Long deviceId) {
        return success(selfIotDeviceService.listUpgradeFirmwareOptions(deviceId));
    }

    @GetMapping("/upgrade/firmwares")
    @Operation(summary = "查询设备兼容OTA固件")
    @PreAuthorize("@ss.hasPermission('hotel:room:query')")
    public CommonResult<List<SelfIotFirmwareOptionRespVO>> listCompatibleFirmwares(@RequestParam("bindId") Long bindId) {
        return success(selfIotDeviceService.listCompatibleFirmwares(bindId));
    }

    @GetMapping("/upgrade/task")
    @Operation(summary = "查询OTA任务状态")
    @PreAuthorize("@ss.hasPermission('hotel:room:query')")
    public CommonResult<SelfIotOtaTaskRespVO> getOtaTask(@RequestParam("taskNo") String taskNo) {
        return success(selfIotDeviceService.getOtaTask(taskNo));
    }

    @GetMapping("/upgrade/tasks")
    @Operation(summary = "查询设备最近OTA任务")
    @PreAuthorize("@ss.hasPermission('hotel:room:query')")
    public CommonResult<List<SelfIotOtaTaskRespVO>> listOtaTasks(
            @RequestParam("bindId") Long bindId,
            @RequestParam(value = "limit", defaultValue = "10") Integer limit) {
        return success(selfIotDeviceService.listOtaTasks(bindId, limit));
    }
}
