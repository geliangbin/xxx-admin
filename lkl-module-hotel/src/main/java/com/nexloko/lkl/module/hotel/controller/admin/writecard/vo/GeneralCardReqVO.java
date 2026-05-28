package com.nexloko.lkl.module.hotel.controller.admin.writecard.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;

/**
 * 制通卡请求 VO
 */
@Data
@Schema(description = "管理后台 - 制通卡请求 VO")
public class GeneralCardReqVO {

    @Schema(description = "酒店ID", requiredMode = Schema.RequiredMode.REQUIRED, example = "1")
    @NotNull(message = "酒店ID不能为空")
    private Long storeId;

    @Schema(description = "卡类型：楼层卡、楼栋卡、全通卡", requiredMode = Schema.RequiredMode.REQUIRED, example = "全通卡")
    @NotBlank(message = "卡类型不能为空")
    private String cardType;

    @Schema(description = "卡号", requiredMode = Schema.RequiredMode.REQUIRED, example = "04AABBCCDD")
    @NotBlank(message = "卡号不能为空")
    private String cardNumber;

    @Schema(description = "有效时间，格式 yyyy-MM-dd HH:mm:ss", requiredMode = Schema.RequiredMode.REQUIRED, example = "2026-03-28 00:00:00")
    @NotBlank(message = "有效时间不能为空")
    private String validTimeStr;

    @Schema(description = "权限：普通卡、应急卡", requiredMode = Schema.RequiredMode.REQUIRED, example = "普通卡")
    @NotBlank(message = "卡片权限不能为空")
    private String permission;

    @Schema(description = "是否作废/重置 baseId", example = "false")
    private Boolean deleteCard;

    @Schema(description = "楼层参数，楼层卡使用，格式：buildId-floorId,buildId-floorId", example = "1-1,1-5,1-27")
    private String floor;

    @Schema(description = "楼栋参数，楼栋卡使用，格式：buildId,buildId", example = "4,1")
    private String build;
}