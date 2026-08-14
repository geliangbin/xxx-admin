package com.nexloko.lkl.module.hotel.controller.admin.cardrecord.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.*;
import java.util.*;
import javax.validation.constraints.*;
import org.springframework.format.annotation.DateTimeFormat;
import java.time.LocalDateTime;

@Schema(description = "管理后台 - 酒店制卡记录新增/修改 Request VO")
@Data
public class CardRecordSaveReqVO {

    @Schema(description = "序号", requiredMode = Schema.RequiredMode.REQUIRED, example = "391")
    private Long id;

    @Schema(description = "酒店id", example = "10845")
    private Long storeId;

    @Schema(description = "订单id", example = "16955")
    private Long orderId;

    @Schema(description = "房间id", example = "23340")
    private Long roomId;

    @Schema(description = "卡号")
    private String cardNumber;

    @Schema(description = "发卡来源（手机NFC制卡/写卡器发卡；历史值 nfc 兼容为手机NFC制卡）", example = "手机NFC制卡")
    private String type;

    @Schema(description = "截止时间/有效时间")
    private LocalDateTime validTime;

    @Schema(description = "基ID", example = "12927")
    private String baseId;

    @Schema(description = "命令")
    private String cmd;

    @Schema(description = "状态（0=已过期，1=生效中，2=已重制，3=已失效，4=制卡失败，5=待写卡确认）", example = "1")
    private Integer status;

    @Schema(description = "操作人")
    private String updateBy;

    @Schema(description = "卡类型（制作房卡、楼层卡、楼栋卡、通卡/全通卡、离线制客房卡、多卡开门、临时制卡）", example = "楼层卡")
    private String cardType;

    @Schema(description = "卡内容（json格式）")
    private String cardContent;

    @Schema(description = "开门权限（普通卡/应急卡）")
    private String permission;

    @Schema(description = "备注")
    private String remark;

    @Schema(description = "楼层数组")
    private String floorArr;

    @Schema(description = "楼栋数组")
    private String buildArr;

}