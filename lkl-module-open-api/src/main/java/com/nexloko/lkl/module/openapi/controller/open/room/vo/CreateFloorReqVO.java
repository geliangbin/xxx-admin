package com.nexloko.lkl.module.openapi.controller.open.room.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;

@Data
@Schema(description = "第三方API - 创建楼层 Request VO")
public class CreateFloorReqVO {

    @Schema(description = "门店ID（AOP自动注入）", example = "31")
    private Long storeId;

    @Schema(description = "楼栋ID", requiredMode = Schema.RequiredMode.REQUIRED, example = "1")
    @NotNull(message = "楼栋ID不能为空")
    private Long buildId;

    @Schema(description = "楼层号", requiredMode = Schema.RequiredMode.REQUIRED, example = "8")
    @NotNull(message = "楼层号不能为空")
    private Integer floorNumber;

    @Schema(description = "楼层映射编号(1-16)", example = "1")
    private String bitNumber;

    @Schema(description = "楼层名称", example = "8楼")
    private String name;

    @Schema(description = "描述", example = "第八层")
    private String description;

    @Schema(description = "备注", example = "备注信息")
    private String remark;

}