package com.nexloko.lkl.module.hotel.controller.admin.storegateway.vo;

import lombok.Data;

@Data
public class StoreGatewayPositionSummaryVO {
    private Integer boundGatewayCount;
    private Integer onlineCount;
    private Integer offlineCount;
    private Integer bleCount;
    private Integer wifiCount;
    private Integer confirmedLockCount;
    private Integer activeChildCount;
    /** 位置分布统计：按位置名称精确归并，兼容多个网关在同一位置。 */
    private java.util.List<PositionStat> positionStats;

    @Data
    public static class PositionStat {
        private String position;
        private Integer gatewayCount;
        private Integer onlineCount;
        private Integer confirmedLockCount;
    }
}
