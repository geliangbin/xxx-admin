package com.nexloko.lkl.module.hotel.controller.admin.floor.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import javax.validation.constraints.NotNull;
import javax.validation.constraints.Size;
import java.util.List;

@Schema(description = "管理后台 - 酒店楼层批量添加 Request VO")
@Data
public class FloorBatchAddReqVO {

    @Schema(description = "所属门店 ID", requiredMode = Schema.RequiredMode.REQUIRED, example = "2")
    @NotNull(message = "请先选择门店")
    private Long storeId;

    @Schema(description = "所属楼栋 ID", requiredMode = Schema.RequiredMode.REQUIRED, example = "7")
    @NotNull(message = "请选择所属楼栋")
    private Long buildId;

    @Schema(description = "开始楼层", requiredMode = Schema.RequiredMode.REQUIRED, example = "1")
    @NotNull(message = "请输入开始楼层")
    private Integer startFloor;

    @Schema(description = "结束楼层", requiredMode = Schema.RequiredMode.REQUIRED, example = "10")
    @NotNull(message = "请输入结束楼层")
    private Integer endFloor;

    @Schema(description = "名称前缀", example = "F")
    private String prefix;

    @Schema(description = "名称后缀", example = "楼")
    private String suffix;

    @Schema(description = "排除楼层", example = "[2,6]")
    private List<Integer> excludeFloors;

    @Schema(description = "描述", example = "批量添加")
    @Size(max = 500, message = "描述长度不能超过 500 个字符")
    private String description;

    @Schema(description = "备注", example = "备注")
    @Size(max = 500, message = "备注长度不能超过 500 个字符")
    private String remark;
}