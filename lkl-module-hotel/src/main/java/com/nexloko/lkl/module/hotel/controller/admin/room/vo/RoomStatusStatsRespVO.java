package com.nexloko.lkl.module.hotel.controller.admin.room.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.ArrayList;
import java.util.List;

/**
 * 房态统计响应 VO。
 *
 * <p>用于小程序端房态统计页面，返回整体房态占比和按楼栋/楼层分组的统计数据。</p>
 */
@Data
@Schema(description = "管理后台 - 房态统计 Response VO")
public class RoomStatusStatsRespVO {

    @Schema(description = "总房间数")
    private Long totalRooms = 0L;

    @Schema(description = "入住中房间数")
    private Long occupiedRooms = 0L;

    @Schema(description = "可用空房数")
    private Long vacantRooms = 0L;

    @Schema(description = "脏房数")
    private Long dirtyRooms = 0L;

    @Schema(description = "停用房间数")
    private Long disabledRooms = 0L;

    @Schema(description = "入住率（百分比）")
    private String occupancyRate = "0.0";

    @Schema(description = "空房率（百分比）")
    private String vacantRate = "0.0";

    @Schema(description = "脏房率（百分比）")
    private String dirtyRate = "0.0";

    @Schema(description = "停用率（百分比）")
    private String disabledRate = "0.0";

    @Schema(description = "每日统计列表（历史时段）")
    private List<DailyStatsVO> dailyStats;

    @Schema(description = "楼栋统计列表")
    private List<BuildingStatsVO> buildingStats;

    @Data
    @Schema(description = "楼栋统计")
    public static class BuildingStatsVO {
        @Schema(description = "楼栋ID")
        private Long id;

        @Schema(description = "楼栋名称")
        private String name;

        @Schema(description = "总房间数")
        private Long total = 0L;

        @Schema(description = "入住中房间数")
        private Long occupied = 0L;

        @Schema(description = "可用空房数")
        private Long vacant = 0L;

        @Schema(description = "脏房数")
        private Long dirty = 0L;

        @Schema(description = "停用房间数")
        private Long disabled = 0L;

        @Schema(description = "入住率（百分比）")
        private String occupiedPercentage = "0.0";

        @Schema(description = "空房率（百分比）")
        private String vacantPercentage = "0.0";

        @Schema(description = "脏房率（百分比）")
        private String dirtyPercentage = "0.0";

        @Schema(description = "停用率（百分比）")
        private String disabledPercentage = "0.0";

        @Schema(description = "楼层统计列表")
        private List<FloorStatsVO> floorList = new ArrayList<>();
    }

    @Data
    @Schema(description = "楼层统计")
    public static class FloorStatsVO {
        @Schema(description = "楼层ID")
        private Long id;

        @Schema(description = "楼层名称")
        private String name;

        @Schema(description = "总房间数")
        private Long total = 0L;

        @Schema(description = "入住中房间数")
        private Long occupied = 0L;

        @Schema(description = "可用空房数")
        private Long vacant = 0L;

        @Schema(description = "脏房数")
        private Long dirty = 0L;

        @Schema(description = "停用房间数")
        private Long disabled = 0L;

        @Schema(description = "入住率（百分比）")
        private String occupiedPercentage = "0.0";

        @Schema(description = "空房率（百分比）")
        private String vacantPercentage = "0.0";

        @Schema(description = "脏房率（百分比）")
        private String dirtyPercentage = "0.0";

        @Schema(description = "停用率（百分比）")
        private String disabledPercentage = "0.0";
    }

    @Data
    @Schema(description = "每日统计")
    public static class DailyStatsVO {
        @Schema(description = "日期")
        private String date;

        @Schema(description = "入住房间数")
        private Long occupiedRooms = 0L;

        @Schema(description = "总房间数")
        private Long totalRooms = 0L;

        @Schema(description = "入住率（百分比）")
        private String occupancyRate = "0.0";
    }
}