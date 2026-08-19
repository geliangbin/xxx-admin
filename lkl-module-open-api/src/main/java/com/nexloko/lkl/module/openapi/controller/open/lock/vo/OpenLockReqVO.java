package com.nexloko.lkl.module.openapi.controller.open.lock.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;

@Data
@Schema(description = "第三方API - 开锁 Request VO")
public class OpenLockReqVO {

    @Schema(description = "房间Id", requiredMode = Schema.RequiredMode.REQUIRED, example = "1200")
    @NotNull(message = "房间Id")
    private Long roomId;

    @Schema(description = "门店ID",  example = "31")
    private Long storeId;

    @Schema(description = "功能模式（02=普通开锁，04=应急开锁，默认02）", example = "02")
    private String functionMode;

}