package com.nexloko.lkl.module.hotel.controller.admin.version.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Schema(description = "管理后台 - 版本管理硬件型号匹配 Response VO")
@Data
public class VersionHardwareMatchRespVO {

    @Schema(description = "是否匹配成功")
    private Boolean matched;

    @Schema(description = "未匹配成功时的提示")
    private String message;

    @Schema(description = "h_device_model.id")
    private Long modelId;

    @Schema(description = "硬件型号")
    private String hardwareVersion;

    @Schema(description = "匹配到的产品名称")
    private String productName;

    @Schema(description = "设备类型")
    private Integer deviceType;

    @Schema(description = "固定固件槽位：当前仅 WiFi 网关返回 wifi；蓝牙网关与普通型号一样返回空")
    private String gatewayFirmwareSlot;
}
