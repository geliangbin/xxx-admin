package com.nexloko.lkl.module.hotel.controller.app.device.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Schema(description = "APP端 - 门店网关响应 VO")
@Data
public class GatewayStoreRespVO {

    @Schema(description = "绑定记录ID", example = "1")
    private Long bindId;

    @Schema(description = "设备ID", example = "1")
    private Long deviceId;

    @Schema(description = "设备MAC", example = "C51EFC2C8902")
    private String deviceMac;

    @Schema(description = "子类型：BLE或WIFI", example = "BLE")
    private String subType;

    @Schema(description = "子类型名称", example = "蓝牙网关")
    private String subTypeName;

    @Schema(description = "位置", example = "大堂")
    private String position;

    @Schema(description = "硬件版本", example = "51")
    private String hardwareVersion;

    @Schema(description = "设备名称", example = "网关设备")
    private String deviceName;

    @Schema(description = "在线状态", example = "在线")
    private String onlineStatus;

    @Schema(description = "绑定时间，格式 yyyy-MM-dd HH:mm:ss", example = "2026-10-16 10:00:00")
    private String bindTime;
}