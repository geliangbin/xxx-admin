package com.nexloko.lkl.module.hotel.controller.admin.floor.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.List;

@Schema(description = "管理后台 - 酒店楼层批量添加 Response VO")
@Data
public class FloorBatchAddRespVO {

    @Schema(description = "门店 ID", example = "2")
    private Long storeId;

    @Schema(description = "楼栋 ID", example = "7")
    private Long buildId;

    @Schema(description = "开始楼层", example = "1")
    private Integer startFloor;

    @Schema(description = "结束楼层", example = "10")
    private Integer endFloor;

    @Schema(description = "范围内总楼层数量", example = "10")
    private Integer totalRangeCount;

    @Schema(description = "排除楼层数量", example = "2")
    private Integer excludeCount;

    @Schema(description = "已存在楼层数量", example = "3")
    private Integer existingCount;

    @Schema(description = "本次实际新增数量", example = "5")
    private Integer addCount;

    @Schema(description = "排除的楼层")
    private List<Integer> excludeFloors;

    @Schema(description = "已存在并跳过的楼层")
    private List<Integer> existingFloors;

    @Schema(description = "本次新增的楼层")
    private List<Integer> addedFloors;

    @Schema(description = "提示信息")
    private String message;
}