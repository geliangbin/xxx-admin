package com.nexloko.lkl.module.openapi.controller.open.card.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@Schema(description = "第三方API - 读卡信息")
public class CardInfoRespVO {

    @Schema(description = "入住单ID", example = "12345")
    private Long orderId;

    @Schema(description = "房间ID", example = "1001")
    private Long roomId;

    @Schema(description = "卡号", example = "04AABBCCDD")
    private String cardNumber;

    @Schema(description = "卡类型（房卡/楼栋卡/楼层卡/全通卡）", example = "房卡")
    private String cardType;

    @Schema(description = "权限（普通权限/应急权限）", example = "普通权限")
    private String permission;

    @Schema(description = "状态（已过期/生效中/已重制/已失效/制卡失败/待写卡确认）", example = "生效中")
    private String status;

    @Schema(description = "制卡时间")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private LocalDateTime createTime;

    @Schema(description = "有效时间")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private LocalDateTime validTime;
}