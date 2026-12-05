package com.nexloko.lkl.module.openapi.controller.open.room.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;

@Data
@Schema(description = "第三方API - 创建房型 Request VO")
public class CreateRoomTypeReqVO {

    @Schema(description = "门店ID（AOP自动注入）", example = "31")
    private Long storeId;

    @Schema(description = "房型名称", requiredMode = Schema.RequiredMode.REQUIRED, example = "大床房")
    @NotBlank(message = "房型名称不能为空")
    private String name;

    @Schema(description = "房型编码", example = "BIG_BED")
    private String code;

    @Schema(description = "床位数", example = "1")
    private Integer bedCount;

    @Schema(description = "面积（平方米）", example = "25")
    private Integer area;

    @Schema(description = "最大入住人数", example = "2")
    private String maxPeople;

    @Schema(description = "描述", example = "标准大床房")
    private String description;

    @Schema(description = "备注", example = "备注信息")
    private String remark;

}