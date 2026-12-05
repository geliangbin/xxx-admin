package com.nexloko.lkl.module.hotel.controller.admin.floor.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import javax.validation.constraints.NotNull;
import java.util.List;

@Schema(description = "管理后台 - 楼层批量新增 Request VO")
@Data
public class FloorBatchSaveReqVO {

    @Schema(description = "门店ID", requiredMode = Schema.RequiredMode.REQUIRED, example = "2")
    @NotNull(message = "请选择门店")
    private Long storeId;

    @Schema(description = "楼栋ID", requiredMode = Schema.RequiredMode.REQUIRED, example = "10")
    @NotNull(message = "请选择所属楼栋")
    private Long buildId;

    @Schema(description = "起始楼层", requiredMode = Schema.RequiredMode.REQUIRED, example = "1")
    @NotNull(message = "请输入起始楼层")
    private Integer startFloor;

    @Schema(description = "结束楼层", requiredMode = Schema.RequiredMode.REQUIRED, example = "10")
    @NotNull(message = "请输入结束楼层")
    private Integer endFloor;

    @Schema(description = "排除楼层", example = "[4, 13]")
    private List<Integer> excludeFloors;

    @Schema(description = "名称前缀", example = "F")
    private String prefix;

    @Schema(description = "名称后缀", example = "楼")
    private String suffix;

    @Schema(description = "描述")
    private String description;

    @Schema(description = "备注")
    private String remark;
}