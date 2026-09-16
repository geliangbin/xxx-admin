package com.nexloko.lkl.module.openapi.controller.open.room.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;

@Data
@Schema(description = "第三方API - 创建楼栋 Request VO")
public class CreateBuildingReqVO {

    @Schema(description = "门店ID（AOP自动注入）", example = "31")
    private Long storeId;

    @Schema(description = "楼栋名称", requiredMode = Schema.RequiredMode.REQUIRED, example = "A栋")
    @NotBlank(message = "楼栋名称不能为空")
    private String name;

    @Schema(description = "楼栋映射编号(1-8)", example = "1")
    private String bitNumber;

    @Schema(description = "描述", example = "主楼")
    private String description;

    @Schema(description = "备注", example = "备注信息")
    private String remark;

}