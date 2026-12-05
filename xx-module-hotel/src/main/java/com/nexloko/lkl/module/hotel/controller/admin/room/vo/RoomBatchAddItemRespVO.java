package com.nexloko.lkl.module.hotel.controller.admin.room.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Schema(description = "管理后台 - 批量添加房间明细 Response VO")
@Data
public class RoomBatchAddItemRespVO {

    @Schema(description = "房间 ID", example = "1001")
    private Long id;

    @Schema(description = "门店 ID", example = "35")
    private Long storeId;

    @Schema(description = "楼栋 ID", example = "10")
    private Long buildId;

    @Schema(description = "楼栋名称", example = "银台大厦酒店1栋")
    private String buildName;

    @Schema(description = "楼层 ID", example = "20")
    private Long floorId;

    @Schema(description = "楼层名称", example = "1层")
    private String floorName;

    @Schema(description = "房间号", example = "10")
    private String num;

    @Schema(description = "房间别名", example = "10")
    private String nickNum;
}