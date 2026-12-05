package com.nexloko.lkl.module.hotel.controller.admin.room.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.List;

@Schema(description = "管理后台 - 批量添加房间 Response VO")
@Data
public class RoomBatchAddRespVO {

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

    @Schema(description = "房型 ID", example = "3")
    private Long typeId;

    @Schema(description = "房型名称", example = "高级双床房")
    private String roomTypeName;

    @Schema(description = "起始序号", example = "1")
    private Integer startNum;

    @Schema(description = "结束序号", example = "10")
    private Integer endNum;

    @Schema(description = "当前范围总数量", example = "10")
    private Integer totalRangeCount;

    @Schema(description = "排除数量", example = "1")
    private Integer excludeCount;

    @Schema(description = "已存在数量", example = "3")
    private Integer existingCount;

    @Schema(description = "实际新增数量", example = "6")
    private Integer addCount;

    @Schema(description = "排除的数字序号")
    private List<Integer> excludeNums;

    @Schema(description = "排除的房间号")
    private List<String> excludeRoomNums;

    @Schema(description = "已存在的房间号")
    private List<String> existingRoomNums;

    @Schema(description = "新增的房间号")
    private List<String> addedRoomNums;

    @Schema(description = "新增房间 ID")
    private List<Long> addedRoomIds;

    @Schema(description = "新增房间明细")
    private List<RoomBatchAddItemRespVO> addedRooms;

    @Schema(description = "排除房间明细")
    private List<RoomBatchAddItemRespVO> excludeRooms;

    @Schema(description = "已存在房间明细")
    private List<RoomBatchAddItemRespVO> existingRooms;

    @Schema(description = "提示消息")
    private String message;
}