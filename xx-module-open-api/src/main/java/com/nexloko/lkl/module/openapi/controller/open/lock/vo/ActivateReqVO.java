package com.nexloko.lkl.module.openapi.controller.open.lock.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import javax.validation.constraints.Min;
import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;

@Data
@Schema(description = "第三方API - 激活门锁 Request VO")
public class ActivateReqVO {

    @Schema(description = "房间Id", requiredMode = Schema.RequiredMode.REQUIRED, example = "1200")
    @NotNull(message = "房间Id")
    private Long roomId;

    @Schema(description = "门店ID", example = "31")
    private Long storeId;

    @Schema(description = "密码有效期(分钟)，默认5分钟，范围1-1440", example = "10")
    @Min(value = 1, message = "密码有效期最小为1分钟")
    private Integer validMinutes;

}