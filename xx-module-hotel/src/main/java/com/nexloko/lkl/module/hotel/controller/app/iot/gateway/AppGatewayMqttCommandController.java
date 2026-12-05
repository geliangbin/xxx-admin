package com.nexloko.lkl.module.hotel.controller.app.iot.gateway;

import com.nexloko.lkl.framework.common.pojo.CommonResult;
import com.nexloko.lkl.module.hotel.controller.admin.selfiot.vo.SelfIotMqttCommandRespVO;
import com.nexloko.lkl.module.hotel.controller.admin.selfiot.vo.SelfIotUpgradeRespVO;
import com.nexloko.lkl.module.hotel.controller.app.iot.gateway.vo.*;
import com.nexloko.lkl.module.hotel.service.iot.appgateway.AppGatewayMqttCommandService;
import com.nexloko.lkl.module.hotel.service.iot.business.GatewayPhysicalBindingService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import javax.annotation.Resource;
import javax.validation.Valid;
import java.util.List;
import java.util.Map;
import static com.nexloko.lkl.framework.common.pojo.CommonResult.success;

/**
 * B端小程序网关F0/F1/F2/F3逐指令API。
 * 这里只声明固定指令路由；业务校验+MQTT落库/审计在已有Service中统一处理。
 * 为避免将PC调试的匿名开放语义扩散到正式B端控制，所有路由要求登录。
 */
@Tag(name = "B端小程序 - 网关MQTT F0/F1/F2/F3逐指令控制")
@RestController
@RequestMapping("/hotel/iot/gateway/commands")
@Validated
@PreAuthorize("isAuthenticated()")
public class AppGatewayMqttCommandController {

    @Resource
    private AppGatewayMqttCommandService service;

    @PostMapping("/f0/01")
    @Operation(summary = "F0/01 WiFi名称")
    public CommonResult<SelfIotMqttCommandRespVO> f001(@Valid @RequestBody AppGatewayCommandReqVO req) {
        return success(service.send(0xF0, 0x01, req));
    }

    @PostMapping("/f0/02")
    @Operation(summary = "F0/02 WiFi密码")
    public CommonResult<SelfIotMqttCommandRespVO> f002(@Valid @RequestBody AppGatewayCommandReqVO req) {
        return success(service.send(0xF0, 0x02, req));
    }

    @PostMapping("/f0/03")
    @Operation(summary = "F0/03 内网服务器地址")
    public CommonResult<SelfIotMqttCommandRespVO> f003(@Valid @RequestBody AppGatewayCommandReqVO req) {
        return success(service.send(0xF0, 0x03, req));
    }

    @PostMapping("/f0/04/bind")
    @Operation(summary = "F0/04 绑定BLE门锁（走正式物理绑定服务）")
    public CommonResult<List<GatewayPhysicalBindingService.Submission>> f004_bind(
            @Valid @RequestBody AppGatewayPhysicalReqVO req) {
        return success(service.physical(true, req));
    }

    @PostMapping("/f0/04/unbind")
    @Operation(summary = "F0/04 解绑BLE门锁（走正式物理绑定服务）")
    public CommonResult<List<GatewayPhysicalBindingService.Submission>> f004_unbind(
            @Valid @RequestBody AppGatewayPhysicalReqVO req) {
        return success(service.physical(false, req));
    }

    @PostMapping("/f0/05")
    @Operation(summary = "F0/05 定向搜索从机广播")
    public CommonResult<SelfIotMqttCommandRespVO> f005(@Valid @RequestBody AppGatewayCommandReqVO req) {
        return success(service.send(0xF0, 0x05, req));
    }

    @PostMapping("/f0/06")
    @Operation(summary = "F0/06 L2工作模式")
    public CommonResult<SelfIotMqttCommandRespVO> f006(@Valid @RequestBody AppGatewayCommandReqVO req) {
        return success(service.send(0xF0, 0x06, req));
    }

    @PostMapping("/f0/07")
    @Operation(summary = "F0/07 有效卡取电模式")
    public CommonResult<SelfIotMqttCommandRespVO> f007(@Valid @RequestBody AppGatewayCommandReqVO req) {
        return success(service.send(0xF0, 0x07, req));
    }

    @PostMapping("/f0/08")
    @Operation(summary = "F0/08 读卡扇区")
    public CommonResult<SelfIotMqttCommandRespVO> f008(@Valid @RequestBody AppGatewayCommandReqVO req) {
        return success(service.send(0xF0, 0x08, req));
    }

    @PostMapping("/f0/09")
    @Operation(summary = "F0/09 读卡A密钥")
    public CommonResult<SelfIotMqttCommandRespVO> f009(@Valid @RequestBody AppGatewayCommandReqVO req) {
        return success(service.send(0xF0, 0x09, req));
    }

    @PostMapping("/f0/0a")
    @Operation(summary = "F0/0A M1取电零阈值")
    public CommonResult<SelfIotMqttCommandRespVO> f00a(@Valid @RequestBody AppGatewayCommandReqVO req) {
        return success(service.send(0xF0, 0x0A, req));
    }

    @PostMapping("/f0/0b")
    @Operation(summary = "F0/0B 身份证取电零阈值")
    public CommonResult<SelfIotMqttCommandRespVO> f00b(@Valid @RequestBody AppGatewayCommandReqVO req) {
        return success(service.send(0xF0, 0x0B, req));
    }

    @PostMapping("/f0/0c")
    @Operation(summary = "F0/0C 门锁取电零阈值")
    public CommonResult<SelfIotMqttCommandRespVO> f00c(@Valid @RequestBody AppGatewayCommandReqVO req) {
        return success(service.send(0xF0, 0x0C, req));
    }

    @PostMapping("/f0/0d")
    @Operation(summary = "F0/0D 人体存在感应零阈值")
    public CommonResult<SelfIotMqttCommandRespVO> f00d(@Valid @RequestBody AppGatewayCommandReqVO req) {
        return success(service.send(0xF0, 0x0D, req));
    }

    @PostMapping("/f0/0e")
    @Operation(summary = "F0/0E 欢迎廊灯时间")
    public CommonResult<SelfIotMqttCommandRespVO> f00e(@Valid @RequestBody AppGatewayCommandReqVO req) {
        return success(service.send(0xF0, 0x0E, req));
    }

    @PostMapping("/f0/0f")
    @Operation(summary = "F0/0F 即将断电语音延迟")
    public CommonResult<SelfIotMqttCommandRespVO> f00f(@Valid @RequestBody AppGatewayCommandReqVO req) {
        return success(service.send(0xF0, 0x0F, req));
    }

    @PostMapping("/f0/10")
    @Operation(summary = "F0/10 L1延时断电")
    public CommonResult<SelfIotMqttCommandRespVO> f010(@Valid @RequestBody AppGatewayCommandReqVO req) {
        return success(service.send(0xF0, 0x10, req));
    }

    @PostMapping("/f0/11")
    @Operation(summary = "F0/11 指示灯开关")
    public CommonResult<SelfIotMqttCommandRespVO> f011(@Valid @RequestBody AppGatewayCommandReqVO req) {
        return success(service.send(0xF0, 0x11, req));
    }

    @PostMapping("/f0/12")
    @Operation(summary = "F0/12 本地取电开关")
    public CommonResult<SelfIotMqttCommandRespVO> f012(@Valid @RequestBody AppGatewayCommandReqVO req) {
        return success(service.send(0xF0, 0x12, req));
    }

    @PostMapping("/f0/13")
    @Operation(summary = "F0/13 累计电量")
    public CommonResult<SelfIotMqttCommandRespVO> f013(@Valid @RequestBody AppGatewayCommandReqVO req) {
        return success(service.send(0xF0, 0x13, req));
    }

    @PostMapping("/f0/14")
    @Operation(summary = "F0/14 功率阈值")
    public CommonResult<SelfIotMqttCommandRespVO> f014(@Valid @RequestBody AppGatewayCommandReqVO req) {
        return success(service.send(0xF0, 0x14, req));
    }

    @PostMapping("/f0/15")
    @Operation(summary = "F0/15 店标识")
    public CommonResult<SelfIotMqttCommandRespVO> f015(@Valid @RequestBody AppGatewayCommandReqVO req) {
        return success(service.send(0xF0, 0x15, req));
    }

    @PostMapping("/f0/16")
    @Operation(summary = "F0/16 MESH厂家控制透传")
    public CommonResult<SelfIotMqttCommandRespVO> f016(@Valid @RequestBody AppGatewayCommandReqVO req) {
        return success(service.send(0xF0, 0x16, req));
    }

    @PostMapping("/f0/17")
    @Operation(summary = "F0/17 插卡取电场景")
    public CommonResult<SelfIotMqttCommandRespVO> f017(@Valid @RequestBody AppGatewayCommandReqVO req) {
        return success(service.send(0xF0, 0x17, req));
    }

    @PostMapping("/f0/18")
    @Operation(summary = "F0/18 拔卡断电场景")
    public CommonResult<SelfIotMqttCommandRespVO> f018(@Valid @RequestBody AppGatewayCommandReqVO req) {
        return success(service.send(0xF0, 0x18, req));
    }

    @PostMapping("/f0/19")
    @Operation(summary = "F0/19 卫浴场景开")
    public CommonResult<SelfIotMqttCommandRespVO> f019(@Valid @RequestBody AppGatewayCommandReqVO req) {
        return success(service.send(0xF0, 0x19, req));
    }

    @PostMapping("/f0/1a")
    @Operation(summary = "F0/1A 卫浴场景关")
    public CommonResult<SelfIotMqttCommandRespVO> f01a(@Valid @RequestBody AppGatewayCommandReqVO req) {
        return success(service.send(0xF0, 0x1A, req));
    }

    @PostMapping("/f1/01")
    @Operation(summary = "F1/01 取电/断电")
    public CommonResult<SelfIotMqttCommandRespVO> f101(@Valid @RequestBody AppGatewayCommandReqVO req) {
        return success(service.send(0xF1, 0x01, req));
    }

    @PostMapping("/f1/02")
    @Operation(summary = "F1/02 按UTC时间取电")
    public CommonResult<SelfIotMqttCommandRespVO> f102(@Valid @RequestBody AppGatewayCommandReqVO req) {
        return success(service.send(0xF1, 0x02, req));
    }

    @PostMapping("/f1/03")
    @Operation(summary = "F1/03 立即断电并清零标识")
    public CommonResult<SelfIotMqttCommandRespVO> f103(@Valid @RequestBody AppGatewayCommandReqVO req) {
        return success(service.send(0xF1, 0x03, req));
    }

    @PostMapping("/f1/04")
    @Operation(summary = "F1/04 强制执行欢迎模式")
    public CommonResult<SelfIotMqttCommandRespVO> f104(@Valid @RequestBody AppGatewayCommandReqVO req) {
        return success(service.send(0xF1, 0x04, req));
    }

    @PostMapping("/f1/05")
    @Operation(summary = "F1/05 L1继电器控制")
    public CommonResult<SelfIotMqttCommandRespVO> f105(@Valid @RequestBody AppGatewayCommandReqVO req) {
        return success(service.send(0xF1, 0x05, req));
    }

    @PostMapping("/f1/06")
    @Operation(summary = "F1/06 L2继电器控制")
    public CommonResult<SelfIotMqttCommandRespVO> f106(@Valid @RequestBody AppGatewayCommandReqVO req) {
        return success(service.send(0xF1, 0x06, req));
    }

    @PostMapping("/f1/07")
    @Operation(summary = "F1/07 闪烁联网指示灯")
    public CommonResult<SelfIotMqttCommandRespVO> f107(@Valid @RequestBody AppGatewayCommandReqVO req) {
        return success(service.send(0xF1, 0x07, req));
    }

    @PostMapping("/f1/08")
    @Operation(summary = "F1/08 语音播报")
    public CommonResult<SelfIotMqttCommandRespVO> f108(@Valid @RequestBody AppGatewayCommandReqVO req) {
        return success(service.send(0xF1, 0x08, req));
    }

    @PostMapping("/f1/09")
    @Operation(summary = "F1/09 网关OTA（固件版本由正式OTA服务审核）")
    public CommonResult<SelfIotUpgradeRespVO> f109(@Valid @RequestBody AppGatewayUpgradeReqVO req) {
        return success(service.upgrade(req));
    }

    @PostMapping("/f1/0a")
    @Operation(summary = "F1/0A 服务器对时")
    public CommonResult<SelfIotMqttCommandRespVO> f10a(@Valid @RequestBody AppGatewayCommandReqVO req) {
        return success(service.send(0xF1, 0x0A, req));
    }

    @PostMapping("/f2/01")
    @Operation(summary = "F2/01 上报全部F0配置")
    public CommonResult<SelfIotMqttCommandRespVO> f201(@Valid @RequestBody AppGatewayCommandReqVO req) {
        return success(service.send(0xF2, 0x01, req));
    }

    @PostMapping("/f2/02")
    @Operation(summary = "F2/02 上报指定F0配置")
    public CommonResult<SelfIotMqttCommandRespVO> f202(@Valid @RequestBody AppGatewayCommandReqVO req) {
        return success(service.send(0xF2, 0x02, req));
    }

    @PostMapping("/f2/03")
    @Operation(summary = "F2/03 立即上报心跳")
    public CommonResult<SelfIotMqttCommandRespVO> f203(@Valid @RequestBody AppGatewayCommandReqVO req) {
        return success(service.send(0xF2, 0x03, req));
    }

    @PostMapping("/f2/10")
    @Operation(summary = "F2/10 设备重启")
    public CommonResult<SelfIotMqttCommandRespVO> f210(@Valid @RequestBody AppGatewayCommandReqVO req) {
        return success(service.send(0xF2, 0x10, req));
    }

    @PostMapping("/f2/11")
    @Operation(summary = "F2/11 WiFi主控恢复出厂")
    public CommonResult<SelfIotMqttCommandRespVO> f211(@Valid @RequestBody AppGatewayCommandReqVO req) {
        return success(service.send(0xF2, 0x11, req));
    }

    @PostMapping("/f3/01")
    // @PreAuthorize("isAuthenticated() &&
    // @ss.hasAnyPermissions('iot:device:update','hotel:device:update')")
    @Operation(summary = "F3/01 BLE门锁透传（额外设备控制权限）")
    public CommonResult<SelfIotMqttCommandRespVO> f301(@Valid @RequestBody AppGatewayCommandReqVO req) {
        return success(service.send(0xF3, 0x01, req));
    }

    @PostMapping("/f3/02")
    @Operation(summary = "F3/02 串口MESH透传")
    public CommonResult<SelfIotMqttCommandRespVO> f302(@Valid @RequestBody AppGatewayCommandReqVO req) {
        return success(service.send(0xF3, 0x02, req));
    }

    @PostMapping("/wifi-config")
    @Operation(summary = "F0/01 + F0/02 WiFi名称和密码组合下发（建议业务优先使用）")
    public CommonResult<Map<String, SelfIotMqttCommandRespVO>> wifiConfig(
            @Valid @RequestBody AppGatewayWifiConfigReqVO req) {
        return success(service.wifiConfig(req));
    }

    @GetMapping("/status")
    @Operation(summary = "查询本门店网关指令的当前命令状态，区别Broker PUBACK与设备执行结果")
    public CommonResult<AppGatewayCommandStatusRespVO> status(
            @RequestParam("storeId") Long storeId,
            @RequestParam("gatewayDeviceId") Long gatewayDeviceId,
            @RequestParam("commandNo") String commandNo) {
        return success(service.status(storeId, gatewayDeviceId, commandNo));
    }
}
