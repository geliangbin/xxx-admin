package com.nexloko.lkl.module.hotel.controller.admin.cardrecord.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.*;
import java.util.*;
import org.springframework.format.annotation.DateTimeFormat;
import java.time.LocalDateTime;
import cn.idev.excel.annotation.*;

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

    @Schema(description = "订单id", example = "16955")
    @ExcelProperty("订单id")
    private Long orderId;

    @Schema(description = "房间id", example = "23340")
    @ExcelProperty("房间id")
    private Long roomId;

    @Schema(description = "卡号")
    @ExcelProperty("卡号")
    private String cardNumber;

    @Schema(description = "类型（nfc/写卡器）", example = "2")
    @ExcelProperty("类型（nfc/写卡器）")
    private String type;

    @Schema(description = "截止时间/有效时间")
    @ExcelProperty("截止时间/有效时间")
    private LocalDateTime validTime;

    @Schema(description = "操作时间")
    @ExcelProperty("操作时间")
    private LocalDateTime createTime;

    @Schema(description = "基ID", example = "12927")
    @ExcelProperty("基ID")
    private String baseId;

    @Schema(description = "命令")
    @ExcelProperty("命令")
    private String cmd;

    @Schema(description = "状态（0=已过期，1=生效中，2=已重制，3=待生效）", example = "1")
    @ExcelProperty("状态（0=已过期，1=生效中，2=已重制，3=待生效）")
    private Integer status;

    @Schema(description = "操作人")
    @ExcelProperty("操作人")
    private String updateBy;

    @Schema(description = "卡类型（楼层卡、楼栋卡、全通卡、升级卡、测试卡）", example = "2")
    @ExcelProperty("卡类型（楼层卡、楼栋卡、全通卡、升级卡、测试卡）")
    private String cardType;

    @Schema(description = "卡内容（json格式）")
    @ExcelProperty("卡内容（json格式）")
    private String cardContent;

    @Schema(description = "权限（应急开门/普通开门）")
    @ExcelProperty("权限（应急开门/普通开门）")
    private String permission;

    @Schema(description = "楼层数组")
    @ExcelProperty("楼层数组")
    private String floorArr;

    @Schema(description = "楼栋数组")
    @ExcelProperty("楼栋数组")
    private String buildArr;

}