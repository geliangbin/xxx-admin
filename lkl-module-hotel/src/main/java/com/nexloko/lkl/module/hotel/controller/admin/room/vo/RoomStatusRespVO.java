package com.nexloko.lkl.module.hotel.controller.admin.room.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.Date;

@Data
@Schema(description = "管理后台 - 房态返回 Response VO")
public class RoomStatusRespVO {

    @Schema(description = "房间ID", example = "1")
    private Long id;

    @Schema(description = "门店ID", example = "1")
    private Long storeId;

    @Schema(description = "楼栋ID", example = "1")
    private Long buildId;

    @Schema(description = "楼层ID", example = "1")
    private Long floorId;

    @Schema(description = "房型ID", example = "1")
    private Long typeId;

    @Schema(description = "房间序号")
    private String num;

    @Schema(description = "房间号")
    private String nickNum;

    @Schema(description = "房间状态")
    private String status;

    @Schema(description = "类型：0=正常房间，1=公用房间/公共区域")
    private Integer type;

    @Schema(description = "兼容旧字段：主门锁MAC")
    private String deviceId;

    @Schema(description = "锁类型")
    private String lockType;

    @Schema(description = "是否已绑定主门锁")
    private Boolean hasMasterLock;

    @Schema(description = "清洁状态")
    private String cleanState;

    @Schema(description = "入住状态 0-未知 1-入住中 2-空房")
    private Integer liveStatus;

    @Schema(description = "入住人数")
    private Integer guestsCount;

    @Schema(description = "发卡数量")
    private Integer cardCount;

    @Schema(description = "电量")
    private String power;

    @Schema(description = "硬件版本")
    private String hardwareVersion;

    @Schema(description = "软件版本")
    private String firmwareVersion;

    @Schema(description = "主门锁最后一次广播电量更新时间")
    private java.time.LocalDateTime lastBroadcastTime;

    @Schema(description = "门店信息")
    private StoreSimpleVO storeVO;

    @Schema(description = "楼栋信息")
    private BuildSimpleVO buildVO;

    @Schema(description = "楼层信息")
    private FloorSimpleVO floorVO;

    @Schema(description = "房型信息")
    private RoomTypeSimpleVO roomTypeVO;

    @Schema(description = "当前入住单")
    private LiveOrderSimpleVO liveOrderVO;

    // =========================
    // 子 VO
    // =========================

    @Data
    public static class StoreSimpleVO {
        private Long id;
        private String name;
    }

    @Data
    public static class BuildSimpleVO {
        private Long id;
        private String name;
        private String code;
    }

    @Data
    public static class FloorSimpleVO {
        private Long id;
        private String name;
        private String code;
    }

    @Data
    public static class RoomTypeSimpleVO {
        private Long id;
        private String name;
        private String code;
    }

    @Data
    public static class LiveOrderSimpleVO {
        private Long id;
        private String code;
        private Long storeId;
        private Long roomId;
        private Integer status;
        private Date liveInAt;
        private Date liveOutAt;
        private Long originalOrderId;
        private Integer isReplaced;
    }
}