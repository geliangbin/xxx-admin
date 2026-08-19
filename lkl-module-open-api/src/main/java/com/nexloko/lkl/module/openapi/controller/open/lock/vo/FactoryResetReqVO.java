package com.nexloko.lkl.module.openapi.controller.open.lock.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import javax.validation.constraints.NotNull;

@Data
@Schema(description = "第三方API - 恢复出厂设置 Request VO")
public class FactoryResetReqVO {

    @Schema(description = "房间Id", requiredMode = Schema.RequiredMode.REQUIRED, example = "1200")
    @NotNull(message = "房间Id")
    private Long roomId;

    @Schema(description = "门店ID", example = "31")
    private Long storeId;

}