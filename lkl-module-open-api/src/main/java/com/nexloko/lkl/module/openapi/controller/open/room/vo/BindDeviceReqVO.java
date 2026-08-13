package com.nexloko.lkl.module.openapi.controller.open.room.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import javax.validation.constraints.NotNull;

@Data
@Schema(description = "第三方API - 房间绑定门锁 Request VO")
public class BindDeviceReqVO {

    @Schema(description = "门店ID", requiredMode = Schema.RequiredMode.REQUIRED, example = "31")
    @NotNull(message = "门店ID不能为空")
    private Long storeId;

    @Schema(description = "房间ID", requiredMode = Schema.RequiredMode.REQUIRED, example = "1001")
    @NotNull(message = "房间ID不能为空")
    private Long roomId;

    @Schema(description = "设备MAC地址", requiredMode = Schema.RequiredMode.REQUIRED, example = "C51EFC2C8902")
    @NotNull(message = "设备MAC地址不能为空")
    private String deviceMac;

}