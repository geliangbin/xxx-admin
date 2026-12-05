package com.nexloko.lkl.module.hotel.controller.admin.floor.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;

@Schema(description = "管理后台 - 楼层新增/修改 Request VO")
@Data
public class FloorSaveReqVO {

    @Schema(description = "楼层ID，修改时必传", example = "1")
    private Long id;

    @Schema(description = "门店ID", requiredMode = Schema.RequiredMode.REQUIRED, example = "2")
    @NotNull(message = "请选择门店")
    private Long storeId;

    @Schema(description = "楼栋ID", requiredMode = Schema.RequiredMode.REQUIRED, example = "10")
    @NotNull(message = "请选择所属楼栋")
    private Long buildId;

    @Schema(description = "楼层号", requiredMode = Schema.RequiredMode.REQUIRED, example = "3")
    @NotNull(message = "请输入楼层号")
    private Integer floorNumber;

    @Schema(description = "楼层映射", example = "3")
    private String bitNumber;

    @Schema(description = "名称", requiredMode = Schema.RequiredMode.REQUIRED, example = "3楼")
    @NotBlank(message = "请输入名称")
    private String name;

    @Schema(description = "描述", example = "客房区域")
    private String description;

    @Schema(description = "备注", example = "备注")
    private String remark;
}