package com.nexloko.lkl.module.hotel.controller.admin.writecard.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 卡片分析返回 VO
 */
@Schema(description = "管理后台 - 卡片分析 Response VO")
@Data
public class CardAnalysisRespVO {

    @Schema(description = "门店ID", example = "36")
    private Long storeId;

    @Schema(description = "卡号")
    private String cardNumber;

    @Schema(description = "卡片绑定房间别名，兼容旧字段", example = "803房")
    private String roomName;

    @Schema(description = "卡片绑定真实房间号，对应 h_room.num", example = "803")
    private String roomNo;

    @Schema(description = "卡片绑定房间别名，对应 h_room.nickNum", example = "803房")
    private String roomAlias;

    @Schema(description = "门锁识别到的真实房间号，兼容旧字段", example = "803")
    private String lockRoomName;

    @Schema(description = "最后一次刷卡门锁实际所在真实房间号，对应 h_room.num", example = "803")
    private String lockRoomNo;

    @Schema(description = "最后一次刷卡门锁实际所在房间别名，对应 h_room.nickNum", example = "803房")
    private String lockRoomAlias;

    @Schema(description = "退房时间")
    private String endTime;

    @Schema(description = "发生时间")
    private String utcTime;

    @Schema(description = "卡片有效期")
    private String cardUtcTime;

    @Schema(description = "电量")
    private String power;

    @Schema(description = "执行结果")
    private String executeResult;

    @Schema(description = "门锁基准ID")
    private String baseId;

    @Schema(description = "房间编码")
    private String roomCode;

    @Schema(description = "门锁状态")
    private String lockStatus;

    @Schema(description = "更新人")
    private String updater;

    @Schema(description = "创建人")
    private String creator;

    @Schema(description = "创建时间")
    private LocalDateTime createTime;

    @Schema(description = "卡片扇区")
    private String cardSector;

    @Schema(description = "卡片 MAC")
    private String cardMac;

    @Schema(description = "卡片基准ID")
    private String cardBaseId;

    @Schema(description = "读卡识别楼栋 bit 掩码", example = "01")
    private String readBuildMask;

    @Schema(description = "读卡识别楼层 bit 掩码", example = "05")
    private String readFloorMask;

    @Schema(description = "卡片内容楼栋 bit 掩码", example = "01")
    private String cardBuildMask;

    @Schema(description = "卡片内容楼层 bit 掩码", example = "0005")
    private String cardFloorMask;

    @Schema(description = "卡片功能模式：03=应急，04=普通", example = "04")
    private String functionMode;

    @Schema(description = "制卡记录中的卡类型：楼层卡、楼栋卡、全通卡、升级卡、测试卡", example = "楼层卡")
    private String cardType;

    @Schema(description = "读卡指令解析出的卡类型：制作房卡、楼层卡、楼栋卡、通卡、离线制作房卡、多卡开门、临时制卡", example = "临时制卡")
    private String cardType1;


    @Schema(description = "卡片状态：0已过期，1生效中，2已重制，3已失效，4制卡失败，5待写卡确认")
    private Integer status;

    @Schema(description = "读卡识别楼栋")
    private String build;

    @Schema(description = "读卡识别楼层")
    private String floor;

    @Schema(description = "卡片权限楼栋")
    private String cardBuild;

    @Schema(description = "卡片权限楼层")
    private String cardFloor;


}