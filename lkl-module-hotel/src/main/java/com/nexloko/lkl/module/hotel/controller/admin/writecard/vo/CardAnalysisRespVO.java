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

    @Schema(description = "分析来源。ISSUANCE_RECORD 表示读卡器识别卡号后查询门店制卡记录")
    private String analysisSource;

    @Schema(description = "按卡号查询时，当前门店是否存在制卡记录")
    private Boolean recordFound;

    @Schema(description = "制卡记录登记的开门权限")
    private String permission;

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

    @Schema(description = "最后一次刷卡日志中，门锁内部存储/上报的房号，对应 cmd 的房号字段", example = "805")
    private String lockStoredRoomNo;

    @Schema(description = "根据门锁 MAC 在后台绑定关系中匹配到的真实房号，对应 h_room.num", example = "805")
    private String lockBoundRoomNo;

    @Schema(description = "根据门锁 MAC 在后台绑定关系中匹配到的房间别名，对应 h_room.nickNum", example = "805房")
    private String lockBoundRoomAlias;

    @Schema(description = "门锁所在房号来源：LOCK_LOG=读卡日志房号，DB_BIND=后台设备绑定，NONE=未匹配")
    private String lockRoomSource;

    @Schema(description = "卡片房间与刷卡门锁房间是否不一致")
    private Boolean roomMismatch;

    @Schema(description = "卡片楼栋与刷卡门锁楼栋是否不一致")
    private Boolean buildMismatch;

    @Schema(description = "卡片楼层与刷卡门锁楼层是否不一致")
    private Boolean floorMismatch;

    @Schema(description = "卡片基准ID与门锁基准ID是否不一致")
    private Boolean baseIdMismatch;

    @Schema(description = "卡片分析综合提示")
    private String analysisWarning;

    @Schema(description = "分析提示对应的统一业务码")
    private Integer analysisWarningCode;

    @Schema(description = "门锁刷卡日志缺失或无法解析的提示")
    private String logAnalysisWarning;

    @Schema(description = "日志提示对应的统一业务码")
    private Integer logAnalysisWarningCode;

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

    @Schema(description = "门锁本次刷卡日志上报楼栋，来自 cmd.buildCode 解析", example = "1栋")
    private String lockReportedBuild;

    @Schema(description = "门锁本次刷卡日志上报楼层，来自 cmd.floorCode 解析", example = "7层")
    private String lockReportedFloor;

    @Schema(description = "门锁 MAC 当前后台绑定房间的楼栋", example = "1栋")
    private String lockBoundBuild;

    @Schema(description = "门锁 MAC 当前后台绑定房间的楼层", example = "8层")
    private String lockBoundFloor;

    @Schema(description = "门锁上报楼栋与后台绑定楼栋是否不一致")
    private Boolean lockBuildBindMismatch;

    @Schema(description = "门锁上报楼层与后台绑定楼层是否不一致")
    private Boolean lockFloorBindMismatch;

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
