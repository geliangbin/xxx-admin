package com.nexloko.lkl.module.hotel.controller.admin.floor.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import javax.validation.constraints.NotNull;
import javax.validation.constraints.NotBlank;
import javax.validation.constraints.Size;

@Schema(description = "管理后台 - 酒店楼层 Base VO")
@Data
public class FloorBaseVO {

    @Schema(description = "所属门店 ID", requiredMode = Schema.RequiredMode.REQUIRED, example = "2")
    @NotNull(message = "请先选择门店")
    private Long storeId;

    @Schema(description = "所属楼栋 ID", requiredMode = Schema.RequiredMode.REQUIRED, example = "4")
    @NotNull(message = "请选择所属楼栋")
    private Long buildId;

    @Schema(description = "楼层号", requiredMode = Schema.RequiredMode.REQUIRED, example = "8")
    @NotNull(message = "请输入楼层号")
    private Integer floorNumber;

    @Schema(description = "楼层映射编号", example = "08")
    @Size(max = 50, message = "楼层映射编号长度不能超过 50 个字符")
    private String bitNumber;

    @Schema(description = "楼层名称", requiredMode = Schema.RequiredMode.REQUIRED, example = "8楼")
    @NotBlank(message = "请输入楼层名称")
    @Size(max = 100, message = "楼层名称长度不能超过 100 个字符")
    private String name;

    @Schema(description = "描述", example = "普通客房楼层")
    @Size(max = 500, message = "描述长度不能超过 500 个字符")
    private String description;

    @Schema(description = "备注", example = "备注信息")
    @Size(max = 500, message = "备注长度不能超过 500 个字符")
    private String remark;
}