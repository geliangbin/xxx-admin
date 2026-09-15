package com.nexloko.lkl.module.hotel.controller.admin.selfiot;

import com.nexloko.lkl.framework.common.pojo.CommonResult;
import com.nexloko.lkl.module.hotel.controller.admin.selfiot.vo.*;
import com.nexloko.lkl.module.hotel.service.selfiot.SelfIotGatewayService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import javax.annotation.Resource;
import javax.validation.Valid;

import static com.nexloko.lkl.framework.common.pojo.CommonResult.success;

@Tag(name = "设备侧 - 自有IoT网关/设备回调")
@RestController
@RequestMapping("/hotel/self-iot/gateway")
@Validated
public class SelfIotGatewayController {

    @Resource
    private SelfIotGatewayService selfIotGatewayService;

    @PostMapping("/heartbeat")
    @Operation(summary = "网关/设备心跳")
    public CommonResult<Boolean> heartbeat(@Valid @RequestBody SelfIotHeartbeatReqDTO reqDTO) {
        return success(selfIotGatewayService.heartbeat(reqDTO));
    }

    @PostMapping("/property")
    @Operation(summary = "设备属性/状态上报")
    public CommonResult<Boolean> reportProperty(@Valid @RequestBody SelfIotPropertyReportReqDTO reqDTO) {
        return success(selfIotGatewayService.reportProperty(reqDTO));
    }

    @PostMapping("/event")
    @Operation(summary = "设备事件上报")
    public CommonResult<Boolean> reportEvent(@Valid @RequestBody SelfIotEventReportReqDTO reqDTO) {
        return success(selfIotGatewayService.reportEvent(reqDTO));
    }

    @PostMapping("/ack")
    @Operation(summary = "设备命令回执")
    public CommonResult<Boolean> ack(@Valid @RequestBody SelfIotCommandAckReqDTO reqDTO) {
        return success(selfIotGatewayService.ack(reqDTO));
    }

    @PostMapping("/ota/progress")
    @Operation(summary = "OTA升级进度上报")
    public CommonResult<Boolean> otaProgress(@Valid @RequestBody SelfIotOtaProgressReqDTO reqDTO) {
        return success(selfIotGatewayService.otaProgress(reqDTO));
    }

    @PostMapping("/ota/reply")
    @Operation(summary = "OTA完成回执", description = "当前简化OTA流程不依赖taskNo；设备/父网关回报实际升级结果，成功后后台同步更新设备当前固件版本")
    public CommonResult<Boolean> otaReply(@Valid @RequestBody SelfIotOtaReplyReqDTO reqDTO) {
        return success(selfIotGatewayService.otaReply(reqDTO));
    }
}
