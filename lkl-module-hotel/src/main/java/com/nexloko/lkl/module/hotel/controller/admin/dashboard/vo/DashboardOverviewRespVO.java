package com.nexloko.lkl.module.hotel.controller.admin.dashboard.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 酒店首页驾驶舱 - 总览响应 VO。
 *
 * <p>设计定位：</p>
 * <ul>
 *     <li>不是传统后台“欢迎页”，而是酒店前台、店长、运维每天打开系统首先看到的运营看板。</li>
 *     <li>所有数字都围绕当前门店 storeId 聚合，避免多门店串数据。</li>
 *     <li>只返回首页需要的数据，不把列表页的大量字段直接暴露给首页。</li>
 * </ul>
 */
@Data
@Schema(description = "管理后台 - 酒店首页驾驶舱总览 Response VO")
public class DashboardOverviewRespVO {

    @Schema(description = "当前门店信息")
    private StoreCardVO store = new StoreCardVO();

    @Schema(description = "房态汇总")
    private RoomSummaryVO roomSummary = new RoomSummaryVO();

    @Schema(description = "设备健康汇总")
    private DeviceSummaryVO deviceSummary = new DeviceSummaryVO();

    @Schema(description = "今日运营汇总")
    private TodaySummaryVO todaySummary = new TodaySummaryVO();

    @Schema(description = "快捷入口")
    private List<QuickEntryVO> quickEntries = new ArrayList<>();

    @Schema(description = "待处理工单的分类统计，按工单记录数计数，不叠加关联聊天消息")
    private List<WorkOrderTypeCountVO> pendingWorkOrderTypes = new ArrayList<>();

    @Data
    public static class WorkOrderTypeCountVO {
        private Integer type;
        private String name;
        private Long count = 0L;

        public WorkOrderTypeCountVO() {}
        public WorkOrderTypeCountVO(Integer type, String name, Long count) {
            this.type = type;
            this.name = name;
            this.count = count;
        }
    }

    @Schema(description = "待处理事项")
    private List<PendingTaskVO> pendingTasks = new ArrayList<>();

    @Schema(description = "需要关注的房间")
    private List<WarningRoomVO> warningRooms = new ArrayList<>();

    @Schema(description = "设备异常/离线提醒")
    private List<DeviceIssueVO> deviceIssues = new ArrayList<>();

    @Schema(description = "房态图表数据")
    private List<NameValueVO> roomStatusChart = new ArrayList<>();

    @Schema(description = "近7个自然日已评价住客体验")
    private ReviewSummaryVO reviewSummary = new ReviewSummaryVO();

    @Data
    public static class ReviewSummaryVO {
        private Long reviewCount = 0L;
        private Long negativeCount = 0L;
        private BigDecimal averageScore = BigDecimal.ZERO;
    }

    @Schema(description = "首页可跳转路由，key 为业务入口，value 为 system_menu 中解析出的真实路由")
    private Map<String, String> routes = new LinkedHashMap<>();

    @Data
    @Schema(description = "当前门店卡片")
    public static class StoreCardVO {
        private Long storeId;
        private String storeName;
        private String address;
        private String contactPhone;
        private String logoUrl;
        private LocalDateTime serverTime;
    }

    @Data
    @Schema(description = "房态汇总")
    public static class RoomSummaryVO {
        private Long totalRooms = 0L;
        private Long enabledRooms = 0L;
        private Long disabledRooms = 0L;
        private Long occupiedRooms = 0L;
        private Long vacantRooms = 0L;
        private Long unknownRooms = 0L;
        private Long cleanRooms = 0L;
        private Long dirtyRooms = 0L;
        private Long roomsWithoutLock = 0L;
        private Long lowPowerRooms = 0L;
        private BigDecimal occupancyRate = BigDecimal.ZERO;
        private BigDecimal dirtyRate = BigDecimal.ZERO;
    }

    @Data
    @Schema(description = "设备健康汇总")
    public static class DeviceSummaryVO {
        private Long boundDevices = 0L;
        private Long onlineDevices = 0L;
        private Long offlineDevices = 0L;
        private Long unknownDevices = 0L;
        private Long gatewayCount = 0L;
        private Long lockCount = 0L;
        private Long powerSwitchCount = 0L;
        private Long beancommDevices = 0L;
        private Long selfGatewayDevices = 0L;
        private BigDecimal onlineRate = BigDecimal.ZERO;
    }

    @Data
    @Schema(description = "今日运营汇总")
    public static class TodaySummaryVO {
        private Long todayCheckInCount = 0L;
        private Long todayCheckoutDueCount = 0L;
        private Long overdueCheckoutCount = 0L;
        private Long todayCardCount = 0L;
        private Long effectiveCardCount = 0L;
        private Long pendingWriteCardCount = 0L;
        private Long unreadChatCount = 0L;
        private Long pendingWorkOrderCount = 0L;
        /** 其他未处理异常告警数量（不含 SUSPECTED_FLY_ROOM）。 */
        private Long pendingAlertCount = 0L;
        /** 未处理的疑似飞房事件，独立于普通异常告警统计。 */
        private Long flyRoomAlertCount = 0L;
        private Long failedNotifyCount = 0L;
    }

    @Data
    @Schema(description = "快捷入口")
    public static class QuickEntryVO {
        private String title;
        private String description;
        private String icon;
        private String routePath;
        private String badgeText;
        private String theme;
    }

    @Data
    @Schema(description = "待处理事项")
    public static class PendingTaskVO {
        private String type;
        private String title;
        private String content;
        private String routePath;
        private Integer level;
        private Long count;
    }

    @Data
    @Schema(description = "需要关注的房间")
    public static class WarningRoomVO {
        private Long roomId;
        private String roomNo;
        private String buildName;
        private String floorName;
        private String cleanState;
        private Integer liveStatus;
        private String power;
        private Boolean hasMasterLock;
        private String reason;
        private String routePath;
    }

    @Data
    @Schema(description = "设备异常提醒")
    public static class DeviceIssueVO {
        private Long bindId;
        private Long roomId;
        private String roomNo;
        private String deviceMac;
        private String deviceName;
        private Integer deviceType;
        private String deviceTypeName;
        private Integer onlineStatus;
        private Integer power;
        private String reason;
        private String routePath;
    }

    @Data
    @Schema(description = "名称数值项")
    public static class NameValueVO {
        private String name;
        private Long value;

        public NameValueVO() {
        }

        public NameValueVO(String name, Long value) {
            this.name = name;
            this.value = value == null ? 0L : value;
        }
    }
}
