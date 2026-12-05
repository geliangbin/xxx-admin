package com.nexloko.lkl.module.hotel.controller.app.alert.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.List;
import java.util.Map;

@Schema(description = "B端 - 飞房预警统计 Response VO")
@Data
public class AppAlertEventStatsRespVO {

    @Schema(description = "柱状图数据（5个时间维度）")
    private List<PeriodStat> chartData;

    @Schema(description = "各时间维度下按事件类型的明细，key 为 periodKey")
    private Map<String, List<TypeStat>> typeStats;

    @Schema(description = "各时间维度下按日期的明细（用于按天分组柱状图），key 为 periodKey")
    private Map<String, List<DailyStat>> dailyStats;

    @Data
    public static class PeriodStat {

        @Schema(description = "维度key：yesterday/last7days/last30days/thisMonth/lastMonth", example = "yesterday")
        private String periodKey;

        @Schema(description = "维度标题", example = "昨天")
        private String periodLabel;

        @Schema(description = "总数", example = "10")
        private Integer totalCount;

        @Schema(description = "已处理数", example = "5")
        private Integer handledCount;

        @Schema(description = "未处理数", example = "5")
        private Integer unhandledCount;
    }

    @Data
    public static class TypeStat {

        @Schema(description = "事件类型", example = "SUSPECTED_FLY_ROOM")
        private String eventType;

        @Schema(description = "事件标题", example = "疑似飞房")
        private String eventTitle;

        @Schema(description = "总数", example = "3")
        private Integer totalCount;

        @Schema(description = "已处理数", example = "1")
        private Integer handledCount;

        @Schema(description = "未处理数", example = "2")
        private Integer unhandledCount;
    }

    @Data
    public static class DailyStat {

        @Schema(description = "日期key，如 2025-09-05", example = "2025-09-05")
        private String dateKey;

        @Schema(description = "日期标题，如 09-05 或 今天/昨天", example = "09-05")
        private String dateLabel;

        @Schema(description = "该日各类型明细")
        private List<TypeStat> typeList;
    }
}