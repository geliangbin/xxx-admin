package com.nexloko.lkl.module.openapi.controller.open.lock.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;

@Data
@Schema(description = "第三方API - 恢复出厂设置 Request VO")
public class FactoryResetReqVO {

    @Schema(description = "设备MAC地址（全部转大写）", requiredMode = Schema.RequiredMode.REQUIRED, example = "C51EFC2C8902")
    @NotBlank(message = "设备MAC地址不能为空")
    private String macValue;

    @Schema(description = "门店ID", requiredMode = Schema.RequiredMode.REQUIRED, example = "31")
    @NotNull(message = "门店ID不能为空")
    private Long storeId;

}