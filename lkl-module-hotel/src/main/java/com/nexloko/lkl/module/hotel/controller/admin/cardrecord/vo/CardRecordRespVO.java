package com.nexloko.lkl.module.hotel.controller.admin.cardrecord.vo;

import cn.idev.excel.annotation.ExcelIgnoreUnannotated;
import cn.idev.excel.annotation.ExcelProperty;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;

@Schema(description = "管理后台 - 酒店制卡记录 Response VO")
@Data
@ExcelIgnoreUnannotated
public class CardRecordRespVO {

    @Schema(description = "序号", requiredMode = Schema.RequiredMode.REQUIRED, example = "391")
    @ExcelProperty("序号")
    private Long id;

    @Schema(description = "酒店id", example = "10845")
    @ExcelProperty("酒店id")
    private Long storeId;

    @Schema(description = "入住单ID", example = "16955")
    @ExcelProperty("入住单ID")
    private Long orderId;

    @Schema(description = "订单号")
    @ExcelProperty("订单号")
    private String orderCode;

    @Schema(description = "房间ID", example = "23340")
    @ExcelProperty("房间ID")
    private Long roomId;

    @Schema(description = "房间号")
    @ExcelProperty("房间号")
    private String roomNo;

    @Schema(description = "h_room.nickNum 原始房间号，兼容前端展示")
    private String roomNickNum;

    @Schema(description = "h_room.num 原始房间序号/房号，兼容前端展示")
    private String roomNum;

    @Schema(description = "房间名称")
    private String roomName;

    @Schema(description = "卡号")
    @ExcelProperty("卡号")
    private String cardNumber;

    @Schema(description = "类型（nfc/写卡器）", example = "写卡器发卡")
    @ExcelProperty("发卡来源")
    private String type;

    @Schema(description = "有效截止时间：房卡可使用的截止时间，不是操作时间")
    @ExcelProperty("有效截止时间")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private LocalDateTime validTime;

    @Schema(description = "操作时间/发卡记录创建时间")
    @ExcelProperty("操作时间")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private LocalDateTime createTime;

    @Schema(description = "基ID", example = "12927")
    @ExcelProperty("基ID")
    private String baseId;

    @Schema(description = "命令")
    @ExcelProperty("命令")
    private String cmd;

    @Schema(description = "状态（0=已过期，1=生效中，2=已重制，3=已失效，4=制卡失败，5=待写卡确认）", example = "1")
    @ExcelProperty("状态（0=已过期，1=生效中，2=已重制，3=已失效，4=制卡失败，5=待写卡确认）")
    private Integer status;

    @Schema(description = "创建人")
    private String creator;

    @Schema(description = "更新人")
    private String updater;

    @JsonIgnore
    private String cardType;

    @Schema(description = "卡类型/权限（房卡、楼层卡、楼栋卡、通卡）", example = "楼层卡")
    @JsonProperty("cardType")
    public String getCardTypeValue() {
        return convertCardTypeToChinese(this.cardType);
    }

    private String convertCardTypeToChinese(String cardType) {
        if (cardType == null) {
            return null;
        }
        switch (cardType) {
            case "ROOM_CARD":
                return "房卡";
            case "FLOOR_CARD":
                return "楼层卡";
            case "BUILDING_CARD":
                return "楼栋卡";
            case "MASTER_CARD":
                return "通卡";
            case "制作房卡":
            case "楼层卡":
            case "楼栋卡":
            case "通卡":
                return cardType;
            default:
                return cardType;
        }
    }

    @Schema(description = "卡内容（json格式），列表页面不展示")
    private String cardContent;

    @Schema(description = "权限（应急开门/普通开门）")
    private String permission;

    @Schema(description = "楼层数组")
    private String floorArr;

    @Schema(description = "楼栋数组")
    private String buildArr;

    @Schema(description = "操作人，优先取更新人，没有更新人时取创建人")
    @ExcelProperty("操作人")
    private String operator;

    @Schema(description = "楼层名称")
    private String floorArrName;

    @Schema(description = "楼栋名称")
    private String buildArrName;

}