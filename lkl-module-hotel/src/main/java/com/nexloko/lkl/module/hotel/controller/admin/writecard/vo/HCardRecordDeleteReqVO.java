package com.nexloko.lkl.module.hotel.controller.admin.writecard.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.nexloko.lkl.framework.common.util.date.LocalDateTimeUtils;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDateTime;
import java.util.Date;

/**
 * 管理后台 - 酒店删卡请求 VO
 *
 * 注意：
 * 1. 原旧接口是 GET 请求，参数通过 query 传入；
 * 2. 为了不改变原有前端传参方式，这里不使用 @RequestBody；
 * 3. 当前删卡核心逻辑只使用 cardNumber；
 * 4. 其他字段保留，是为了兼容原 HCardRecord 参数结构。
 */
@Data
@Schema(description = "管理后台 - 酒店删卡请求 VO")
public class HCardRecordDeleteReqVO {

    @Schema(description = "序号", example = "1")
    private Long id;

    @Schema(description = "酒店ID", example = "1")
    private Long storeId;

    @Schema(description = "订单ID", example = "1001")
    private Long orderId;

    @Schema(description = "房间ID", example = "101")
    private Long roomId;

    @Schema(description = "卡号", example = "04AABBCCDD")
    private String cardNumber;

    @Schema(description = "类型：nfc / 写卡器", example = "写卡器")
    private String type;

    @Schema(description = "截止时间 / 有效时间", example = "2026-04-28 12:00:00")
    @JsonDeserialize(using = LocalDateTimeUtils.JacksonDeserializer.class)
    @JsonSerialize(using = LocalDateTimeUtils.JacksonSerializer.class)
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime validTime;

    @Schema(description = "创建时间", example = "2026-04-28 12:00:00")
    @JsonDeserialize(using = LocalDateTimeUtils.JacksonDeserializer.class)
    @JsonSerialize(using = LocalDateTimeUtils.JacksonSerializer.class)
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;

    @Schema(description = "基ID", example = "123456")
    private String baseId;

    @Schema(description = "命令")
    private String cmd;

    @Schema(description = "命令1")
    private String cmd1;

    @Schema(description = "状态：0=已过期，1=生效中，2=已重制，3=已失效", example = "1")
    private Integer status;

    @Schema(description = "更新人")
    private String updateBy;

    @Schema(description = "卡类型：楼层卡、楼栋卡、全通卡、升级卡、测试卡", example = "全通卡")
    private String cardType;

    @Schema(description = "卡内容 JSON")
    private String cardContent;

    @Schema(description = "有效时间字符串", example = "2026-04-28 12:00:00")
    private String validTimeStr;

    @Schema(description = "楼层")
    private String floor;

    @Schema(description = "楼栋")
    private String build;

    @Schema(description = "权限")
    private String permission;

    @Schema(description = "是否删卡")
    private Boolean deleteCard;

    @Schema(description = "楼层数组")
    private String floorArr;

    @Schema(description = "楼栋数组")
    private String buildArr;

    @Schema(description = "MAC 值")
    private String macValue;

    @Schema(description = "房间名称")
    private String roomName;

    @Schema(description = "锁内房间名称")
    private String lockRoomName;

    @Schema(description = "UTC 时间")
    private String utcTime;

    @Schema(description = "卡片楼层")
    private String cardFloor;

    @Schema(description = "卡片楼栋")
    private String cardBuild;

    @Schema(description = "卡片 UTC 时间")
    private String cardUtcTime;

    @Schema(description = "卡片 BaseId")
    private String cardBaseId;

    @Schema(description = "卡片扇区")
    private String cardSector;

    @Schema(description = "卡片 MAC")
    private String cardMac;

    @Schema(description = "电量")
    private String power;

    @Schema(description = "执行结果")
    private String executeResult;

    @Schema(description = "门锁状态")
    private String lockStatus;

    @Schema(description = "房间编码")
    private String roomCode;

    @Schema(description = "结束时间")
    private String endTime;

    @Schema(description = "用户名")
    private String username;

    @Schema(description = "密码")
    private String password;

}