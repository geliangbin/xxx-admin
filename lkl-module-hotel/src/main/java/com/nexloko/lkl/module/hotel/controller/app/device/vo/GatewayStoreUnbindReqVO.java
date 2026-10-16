package com.nexloko.lkl.module.hotel.controller.app.device.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import javax.validation.constraints.NotNull;

@Schema(description = "APP端 - 网关解绑门店请求 VO")
@Data
public class GatewayStoreUnbindReqVO {

    @Schema(description = "绑定记录ID", requiredMode = Schema.RequiredMode.REQUIRED, example = "1")
    @NotNull(message = "绑定记录ID不能为空")
    private Long bindId;
}