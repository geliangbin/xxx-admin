package com.nexloko.lkl.module.openapi.controller.open.card.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;
import java.time.LocalDateTime;

@Data
@Schema(description = "第三方API - 制作房卡 Request VO")
public class MakeRoomCardReqVO {

    @Schema(description = "门店ID", requiredMode = Schema.RequiredMode.REQUIRED, example = "31")
    @NotNull(message = "门店ID不能为空")
    private Long storeId;

    @Schema(description = "入住单ID", requiredMode = Schema.RequiredMode.REQUIRED, example = "12345")
    @NotNull(message = "入住单ID不能为空")
    private Long orderId;

    @Schema(description = "房间ID", requiredMode = Schema.RequiredMode.REQUIRED, example = "1001")
    @NotNull(message = "房间ID不能为空")
    private Long roomId;

    @Schema(description = "卡号（物理卡号，后端自动补位至10位）", requiredMode = Schema.RequiredMode.REQUIRED, example = "04AABBCCDD")
    @NotBlank(message = "卡号不能为空")
    private String cardNumber;

    @Schema(description = "卡类型（0=普通卡，1=应急卡）", requiredMode = Schema.RequiredMode.REQUIRED, example = "0")
    @NotNull(message = "卡类型不能为空")
    private Integer cardType;

    @Schema(description = "有效时间（格式：yyyy-MM-dd HH:mm:ss，默认使用订单退房时间）", example = "2026-08-14 12:00:00")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime validTime;

}