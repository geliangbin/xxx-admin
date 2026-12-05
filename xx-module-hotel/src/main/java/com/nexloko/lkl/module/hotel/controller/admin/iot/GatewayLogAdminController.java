package com.nexloko.lkl.module.hotel.controller.admin.iot;

import com.nexloko.lkl.framework.common.pojo.CommonResult;
import com.nexloko.lkl.module.hotel.service.iot.gatewaylog.GatewayLogQueryService;
import com.nexloko.lkl.module.hotel.service.iot.gatewaylog.GatewayLogCaptureService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

import static com.nexloko.lkl.framework.common.pojo.CommonResult.success;

/** Secure formal console. Must NEVER inherit the public MQTT debug console authorization. */
@Tag(name = "管理后台 - 网关上下行审计日志")
@RestController
@RequestMapping("/iot/gateway-logs")
@RequiredArgsConstructor
public class GatewayLogAdminController {
    private final GatewayLogQueryService service;
    private final GatewayLogCaptureService captureService;

    @GetMapping("/status")
    @Operation(summary = "审计开关与本实例写入诊断（用于排查空日志）")
    @PreAuthorize("@ss.hasPermission('iot:gateway-log:query')")
    public CommonResult<Map<String, Object>> status() {
        return success(captureService.diagnostic());
    }


    @GetMapping("/rooms")
    @Operation(summary = "按授权门店获取精简的房间筛选选项")
    @PreAuthorize("@ss.hasPermission('iot:gateway-log:query')")
    public CommonResult<java.util.List<Map<String, Object>>> rooms(@RequestParam("storeId") Long storeId) {
        return success(service.roomOptions(storeId));
    }

    @GetMapping("/page")
    @Operation(summary = "按授权门店分页查询网关日志（不返回敏感原文）")
    @PreAuthorize("@ss.hasPermission('iot:gateway-log:query')")
    public CommonResult<Map<String, Object>> page(@RequestParam Map<String, String> params) {
        return success(service.page(params));
    }

    @GetMapping("/summary")
    @Operation(summary = "在授权范围内统计日志上下行")
    @PreAuthorize("@ss.hasPermission('iot:gateway-log:query')")
    public CommonResult<Map<String, Object>> summary(@RequestParam Map<String, String> params) {
        return success(service.summary(params));
    }

    @GetMapping("/{ingestId}")
    @Operation(summary = "查看非敏感明细")
    @PreAuthorize("@ss.hasPermission('iot:gateway-log:detail')")
    public CommonResult<Map<String, Object>> detail(@PathVariable String ingestId) {
        return success(service.detail(ingestId, false));
    }

    @GetMapping("/raw/{ingestId}")
    @Operation(summary = "高权限查看包含完整HEX及可能含Wi-Fi密码的原文（记录访问审计）")
    @PreAuthorize("@ss.hasPermission('iot:gateway-log:raw')")
    public CommonResult<Map<String, Object>> raw(@PathVariable String ingestId) {
        return success(service.detail(ingestId, true));
    }
}
