package com.nexloko.lkl.module.openapi.controller.open.card.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;

@Data
@Schema(description = "第三方API - 制卡结果上报 Request VO")
public class CardNotifyReqVO {

    @Schema(description = "制卡记录ID（制卡接口返回的cardRecordId）", example = "20001")
    private Long cardRecordId;

    @Schema(description = "门店ID（由AOP自动注入，无需手动传入）", example = "36")
    private Long storeId;

    @Schema(description = "入住单ID", example = "1001")
    private Long orderId;

    @Schema(description = "房间ID", example = "101")
    private Long roomId;

    @Schema(description = "卡号（物理卡号）", requiredMode = Schema.RequiredMode.REQUIRED, example = "04AABBCCDD")
    @NotBlank(message = "卡号不能为空")
    private String cardNumber;

    @Schema(description = "写卡是否成功", requiredMode = Schema.RequiredMode.REQUIRED, example = "true")
    @NotNull(message = "写卡结果不能为空")
    private Boolean success;

    @Schema(description = "失败原因（成功时可为空）", example = "读卡器连接失败")
    private String errorMsg;

    @Schema(description = "本地发卡器返回码", example = "0")
    private String localCode;

    @Schema(description = "本地发卡器原始返回内容")
    private String localRaw;

}