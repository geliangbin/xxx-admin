package com.nexloko.lkl.module.openapi.controller.open.card.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;

@Data
@Schema(description = "第三方API - 制作楼层卡 Request VO")
public class MakeFloorCardReqVO {

    @Schema(description = "门店ID", requiredMode = Schema.RequiredMode.REQUIRED, example = "31")
    @NotNull(message = "门店ID不能为空")
    private Long storeId;

    @Schema(description = "卡号（物理卡号，后端自动补位至10位）", requiredMode = Schema.RequiredMode.REQUIRED, example = "04AABBCCDD")
    @NotBlank(message = "卡号不能为空")
    private String cardNumber;

    @Schema(description = "权限（0=普通权限，1=应急权限）", requiredMode = Schema.RequiredMode.REQUIRED, example = "0")
    @NotNull(message = "权限不能为空")
    private Integer permission;

    @Schema(description = "楼层参数（格式：buildId-floorId,buildId-floorId）", requiredMode = Schema.RequiredMode.REQUIRED, example = "1-101,1-102,1-103")
    @NotBlank(message = "楼层参数不能为空")
    private String floor;

    @Schema(description = "有效时间（格式：yyyy-MM-dd HH:mm:ss）", requiredMode = Schema.RequiredMode.REQUIRED, example = "2026-12-31 23:59:59")
    @NotBlank(message = "有效时间不能为空")
    private String validTimeStr;

}