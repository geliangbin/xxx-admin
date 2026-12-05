package com.nexloko.lkl.module.hotel.controller.admin.writecard.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import org.springframework.format.annotation.DateTimeFormat;

import javax.validation.constraints.NotBlank;
import java.util.Date;

/**
 * 管理后台 - 删卡请求 VO
 *
 * 说明：
 * 1. 当前接口是 GET 请求，所以这些字段通过 query params 传入；
 * 2. 核心必传字段是 cardNumber；
 * 3. 其它字段保留，是为了兼容你旧 HCardRecord 直接接收参数的方式。
 */
@Data
@Schema(description = "管理后台 - 删卡请求 VO")
public class DeleteProductionCardReqVO {

    @Schema(description = "酒店ID / 门店ID", example = "1")
    private Long storeId;

    @Schema(description = "入住订单ID", example = "1001")
    private Long orderId;

    @Schema(description = "房间ID", example = "101")
    private Long roomId;

    @Schema(description = "卡号", requiredMode = Schema.RequiredMode.REQUIRED, example = "04AABBCCDD")
    @NotBlank(message = "卡号不能为空")
    private String cardNumber;

    @Schema(description = "类型：nfc / 写卡器", example = "写卡器")
    private String type;

    @Schema(description = "有效时间", example = "2026-04-28 18:00:00")
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private Date validTime;

    @Schema(description = "卡类型：楼层卡、楼栋卡、全通卡、升级卡、测试卡、普通房卡", example = "普通房卡")
    private String cardType;

    @Schema(description = "baseId", example = "123456")
    private String baseId;

    @Schema(description = "指令", example = "A4000090698479200000000000000002028CC56D")
    private String cmd;

    @Schema(description = "状态：0已过期 1生效中 2已重制 3已失效", example = "1")
    private Integer status;

    @Schema(description = "更新人", example = "admin")
    private String updateBy;

    @Schema(description = "卡内容 JSON")
    private String cardContent;

    @Schema(description = "权限")
    private String permission;

    @Schema(description = "楼层数组")
    private String floorArr;

    @Schema(description = "楼栋数组")
    private String buildArr;

}