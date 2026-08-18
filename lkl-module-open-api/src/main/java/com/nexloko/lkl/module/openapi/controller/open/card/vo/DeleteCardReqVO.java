package com.nexloko.lkl.module.openapi.controller.open.card.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import javax.validation.constraints.NotBlank;

@Data
@Schema(description = "第三方API - 删卡 Request VO")
public class DeleteCardReqVO {

    @Schema(description = "门店ID", example = "31")
    private Long storeId;

    @Schema(description = "卡号", requiredMode = Schema.RequiredMode.REQUIRED, example = "04AABBCCDD")
    @NotBlank(message = "卡号不能为空")
    private String cardNumber;

}