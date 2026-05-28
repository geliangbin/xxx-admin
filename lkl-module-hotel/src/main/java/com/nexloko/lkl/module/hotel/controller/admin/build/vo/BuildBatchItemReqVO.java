package com.nexloko.lkl.module.hotel.controller.admin.build.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import javax.validation.constraints.NotBlank;

@Schema(description = "管理后台 - 楼栋批量新增明细 Request VO")
@Data
public class BuildBatchItemReqVO {

    @Schema(description = "名称", requiredMode = Schema.RequiredMode.REQUIRED, example = "A栋")
    @NotBlank(message = "请输入楼栋名称")
    private String name;

    @Schema(description = "楼栋编码", example = "1")
    private String code;

    @Schema(description = "位编号", example = "01")
    private String bitNumber;

    @Schema(description = "描述", example = "主楼")
    private String description;

    @Schema(description = "备注", example = "备注")
    private String remark;

}