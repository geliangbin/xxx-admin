package com.nexloko.lkl.module.hotel.controller.app.device.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;

@Schema(description = "APP端 - 门锁详情响应 VO")
@Data
public class AppLockDetailRespVO {

    @Schema(description = "设备ID", example = "1")
    private Long deviceId;

    @Schema(description = "设备MAC", example = "AA:BB:CC:DD:EE:FF")
    private String deviceMac;

    @Schema(description = "设备SN", example = "SN123456789")
    private String deviceSn;

    @Schema(description = "设备名称", example = "客房门锁")
    private String deviceName;

    @Schema(description = "产品名称", example = "智能门锁")
    private String productName;

    @Schema(description = "设备类型：1门锁，2干接点模块，3门锁模块，4取电开关，5蓝牙485模块，6发卡器，7网关，8梯禁，9门禁，99未知", example = "1")
    private Integer deviceType;

    @Schema(description = "绑定角色：MASTER_LOCK主门锁，POWER_SWITCH取电开关，GATEWAY网关，ACCESS_CONTROL门禁，ELEVATOR梯禁，BLE_485蓝牙485模块，DRY_CONTACT干接点模块，DOOR_LOCK_MODULE门锁模块，OTHER其他")
    private String bindRole;

    @Schema(description = "门锁状态：0未知，1关，2开", example = "1")
    private String lockStatus;

    @Schema(description = "电池电量", example = "85")
    private Integer power;

    @Schema(description = "在线状态：0离线，1在线", example = "1")
    private Integer onlineStatus;

    @Schema(description = "激活状态：0未激活，1已激活", example = "1")
    private Integer activationStatus;

    @Schema(description = "绑定时间")
    private LocalDateTime bindTime;

    @Schema(description = "绑定操作人名称", example = "张三")
    private String operatorName;

    @Schema(description = "固件版本", example = "V1.0.0")
    private String firmwareVersion;

    @Schema(description = "硬件版本", example = "01")
    private String hardwareVersion;

    @Schema(description = "门锁最后一次可核验的蓝牙广播时间")
    private LocalDateTime lastBroadcastTime;

    @Schema(description = "绑定Id", example = "1")
    private Long bindId;
}
