package com.nexloko.lkl.module.hotel.controller.admin.room.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import javax.validation.constraints.NotNull;
import java.util.List;

@Schema(description = "管理后台 - 房间批量创建 Request VO")
@Data
public class RoomBatchSaveReqVO {

    @Schema(description = "门店 ID", requiredMode = Schema.RequiredMode.REQUIRED, example = "35")
    @NotNull(message = "门店不能为空")
    private Long storeId;

    @Schema(description = "楼栋 ID", requiredMode = Schema.RequiredMode.REQUIRED, example = "10")
    @NotNull(message = "楼栋不能为空")
    private Long buildId;

    @Schema(description = "楼层 ID", requiredMode = Schema.RequiredMode.REQUIRED, example = "20")
    @NotNull(message = "楼层不能为空")
    private Long floorId;

    @Schema(description = "房型 ID", requiredMode = Schema.RequiredMode.REQUIRED, example = "3")
    @NotNull(message = "房型不能为空")
    private Long typeId;

    @Schema(description = "开始房号序号", requiredMode = Schema.RequiredMode.REQUIRED, example = "1")
    @NotNull(message = "开始房号不能为空")
    private Integer startNum;

    @Schema(description = "结束房号序号", requiredMode = Schema.RequiredMode.REQUIRED, example = "10")
    @NotNull(message = "结束房号不能为空")
    private Integer endNum;

    @Schema(description = "房间号前缀", example = "8")
    private String prefix;

    @Schema(description = "房间号后缀", example = "房")
    private String suffix;

    @Schema(description = "排除的房间序号", example = "[3, 5]")
    private List<Integer> excludeNums;

    @Schema(description = "房间状态：0停用，1启用", example = "1")
    private String status;

    @Schema(description = "清洁状态", example = "干净房")
    private String cleanState;

    @Schema(description = "房间类型")
    private Integer type;

    @Schema(description = "备注")
    private String remark;
}