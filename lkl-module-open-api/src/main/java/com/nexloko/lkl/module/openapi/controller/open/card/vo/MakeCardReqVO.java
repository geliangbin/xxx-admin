package com.nexloko.lkl.module.openapi.controller.open.card.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;

@Data
@Schema(description = "第三方API - 通用制卡 Request VO")
public class MakeCardReqVO {

    @Schema(description = "门店ID", requiredMode = Schema.RequiredMode.REQUIRED, example = "31")
    @NotNull(message = "门店ID不能为空")
    private Long storeId;

    @Schema(description = "入住单ID（房卡必填）", example = "12345")
    private Long orderId;

    @Schema(description = "房间ID（房卡必填）", example = "1001")
    private Long roomId;

    @Schema(description = "卡号（物理卡号，后端自动补位至10位）", requiredMode = Schema.RequiredMode.REQUIRED, example = "04AABBCCDD")
    @NotBlank(message = "卡号不能为空")
    private String cardNumber;

    @Schema(description = "卡类型（0=房卡，1=楼栋卡，2=楼层卡，3=全通卡）", requiredMode = Schema.RequiredMode.REQUIRED, example = "0")
    @NotNull(message = "卡类型不能为空")
    private Integer cardType;

    @Schema(description = "权限（0=普通权限，1=应急权限）", requiredMode = Schema.RequiredMode.REQUIRED, example = "0")
    @NotNull(message = "权限不能为空")
    private Integer permission;

    @Schema(description = "楼栋ID列表（楼栋卡传buildId,buildId；楼层卡可不传）", example = "1,2")
    private String building;

    @Schema(description = "楼层ID映射（楼层卡传buildId-floorId,buildId-floorId）", example = "1-101,1-102")
    private String floor;

    @Schema(description = "有效期字符串（格式：yyyy-MM-dd HH:mm:ss）", example = "2026-08-14 12:00:00")
    private String validTimeStr;

}