package com.nexloko.lkl.module.hotel.controller.admin.liveorder.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 房间详情基础信息 VO
 *
 * 说明：
 * 这个 VO 专门用于接收：
 * 1. 入住单 h_live_order
 * 2. 房间 h_room
 * 3. 房型 h_room_type
 * 4. 楼栋 h_build
 * 5. 楼层 h_floor
 *
 * 注意：
 * 这个 VO 只放基础详情字段，不放入住人、写卡记录、门锁日志列表。
 */
@Data
@Schema(description = "管理后台 - 房间详情基础信息 VO")
public class RoomDetailBaseVO {

    // =========================
    // 入住单信息
    // =========================

    @Schema(description = "入住单ID")
    private Long orderId;

    @Schema(description = "入住单编号")
    private String orderCode;

    @Schema(description = "门店ID")
    private Long storeId;

    @Schema(description = "房间ID")
    private Long roomId;

    @Schema(description = "入住单状态")
    private Integer orderStatus;

    @Schema(description = "入住时间")
    private LocalDateTime liveInAt;

    @Schema(description = "退房时间")
    private LocalDateTime liveOutAt;

    @Schema(description = "创建人")
    private String creator;

    @Schema(description = "创建时间")
    private LocalDateTime createTime;

    @Schema(description = "更新人")
    private String updater;

    @Schema(description = "更新时间")
    private LocalDateTime updateTime;

    // =========================
    // 房间信息
    // =========================

    @Schema(description = "房间号")
    private String roomNum;

    @Schema(description = "房间昵称号")
    private String roomNickNum;

    @Schema(description = "门锁设备ID")
    private String deviceId;

    @Schema(description = "楼栋ID")
    private Long buildId;

    @Schema(description = "楼层ID")
    private Long floorId;

    @Schema(description = "房型ID")
    private Long typeId;

    // =========================
    // 房型、楼栋、楼层信息
    // =========================

    @Schema(description = "房型名称")
    private String roomTypeName;

    @Schema(description = "楼栋名称")
    private String buildName;

    @Schema(description = "楼层编号")
    private Integer floorNumber;
}