package com.nexloko.lkl.module.hotel.controller.app.device.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;

@Schema(description = "APP端 - 网关绑定门店请求 VO")
@Data
public class GatewayStoreBindReqVO {

    @Schema(description = "门店ID", requiredMode = Schema.RequiredMode.REQUIRED, example = "1")
    @NotNull(message = "门店ID不能为空")
    private Long storeId;

    @Schema(description = "设备ID", requiredMode = Schema.RequiredMode.REQUIRED, example = "1")
    @NotNull(message = "设备ID不能为空")
    private Long deviceId;

    @Schema(description = "设备MAC", requiredMode = Schema.RequiredMode.REQUIRED, example = "C51EFC2C8902")
    @NotBlank(message = "设备MAC不能为空")
    private String deviceMac;

    @Schema(description = "子类型：BLE或WIFI", requiredMode = Schema.RequiredMode.REQUIRED, example = "BLE")
    @NotBlank(message = "子类型不能为空")
    private String subType;

    @Schema(description = "位置", requiredMode = Schema.RequiredMode.REQUIRED, example = "大堂")
    @NotBlank(message = "位置不能为空")
    private String position;
}