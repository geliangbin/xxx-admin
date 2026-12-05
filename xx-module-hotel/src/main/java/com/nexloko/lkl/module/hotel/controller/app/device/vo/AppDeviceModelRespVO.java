package com.nexloko.lkl.module.hotel.controller.app.device.vo;

import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Schema(description = "APP端 - 设备门锁型号响应")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AppDeviceModelRespVO {

    @Parameter(name = "deviceId", description = "设备ID", example = "1")
    private Long deviceId;

    @Parameter(name = "deviceMac", description = "设备MAC", example = "C51EFC2C8902")
    private String deviceMac;

    @Parameter(name = "productName", description = "产品名称", example = "门锁")
    private String productName;

    @Parameter(name = "deviceType", description = "设备类型：1门锁，2干接点模块，3门锁模块，4取电开关，5蓝牙485模块，6发卡器，7网关，8梯禁，9门禁", example = "1")
    private Integer deviceType;

    @Parameter(name = "modelId", description = "设备型号ID", example = "1")
    private Long modelId;

    @Parameter(name = "protocolVersion", description = "协议版本", example = "20")
    private String protocolVersion;

    @Parameter(name = "hardwareVersion", description = "硬件版本", example = "01")
    private String hardwareVersion;

    @Parameter(name = "deviceLevel", description = "设备层级：1主设备/网关，2子设备，3独立设备", example = "1")
    private Integer deviceLevel;

    @Parameter(name = "parentRequired", description = "子设备是否必须绑定父设备：0否，1是", example = "1")
    private Integer parentRequired;

    @Parameter(name = "roomBindable", description = "是否允许绑定到房间：0否，1是", example = "1")
    private Integer roomBindable;

    @Parameter(name = "status", description = "启用状态：0禁用，1启用", example = "1")
    private Integer status;

    @Parameter(name = "hardwareConfig", description = "硬件配置说明", example = "支持蓝牙开锁")
    private String hardwareConfig;

    @Parameter(name = "functionDesc", description = "功能描述", example = "智能门锁")
    private String functionDesc;
}