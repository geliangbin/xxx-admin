package com.nexloko.lkl.module.hotel.controller.app.lock.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.List;

@Data
@Schema(description = "企业端 - 门锁安装调试汇总 Response VO")
public class LockInstallSummaryRespVO {

    @Schema(description = "按维度的汇总统计（已完成/未完成）")
    private List<StatItem> stats;

    @Schema(description = "当前页房间安装调试状态列表")
    private List<RoomInstallStatusVO> list;

    @Schema(description = "房间总数", example = "120")
    private Long total;

    @Data
    public static class StatItem {

        @Schema(description = "维度key：bind/physical/connect/verify", example = "bind")
        private String key;

        @Schema(description = "维度标题", example = "安装绑定")
        private String title;

        @Schema(description = "已完成数量", example = "10")
        private Integer done;

        @Schema(description = "未完成数量", example = "5")
        private Integer todo;
    }

    @Data
    public static class RoomInstallStatusVO {

        @Schema(description = "房间ID", example = "1")
        private Long roomId;

        @Schema(description = "门店ID", example = "1")
        private Long storeId;

        @Schema(description = "房间号", example = "8001")
        private String nickNum;

        @Schema(description = "房间序号")
        private String num;

        @Schema(description = "楼栋ID")
        private Long buildId;

        @Schema(description = "楼层ID")
        private Long floorId;

        @Schema(description = "房型ID")
        private Long typeId;

        @Schema(description = "房间状态")
        private String status;

        @Schema(description = "入住状态 0-未知 1-入住中 2-空房")
        private Integer liveStatus;

        @Schema(description = "清洁状态")
        private String cleanState;

        @Schema(description = "主门锁MAC")
        private String deviceMac;

        @Schema(description = "硬件版本")
        private String hardwareVersion;

        @Schema(description = "固件版本")
        private String firmwareVersion;

        @Schema(description = "电量")
        private Integer powerLevel;

        @Schema(description = "是否已绑定主门锁")
        private Boolean hasBoundLock;

        @Schema(description = "安装绑定是否完成")
        private Boolean bindDone;

        @Schema(description = "物理安装检验是否完成")
        private Boolean physicalDone;

        @Schema(description = "门锁蓝牙测试是否完成")
        private Boolean connectDone;

        @Schema(description = "综合信息验证是否完成")
        private Boolean verifyDone;
    }
}