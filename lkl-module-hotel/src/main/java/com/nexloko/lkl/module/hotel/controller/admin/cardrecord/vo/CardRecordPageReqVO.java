package com.nexloko.lkl.module.hotel.controller.admin.cardrecord.vo;

import com.nexloko.lkl.framework.common.pojo.PageParam;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDateTime;
import java.util.Collection;

import static com.nexloko.lkl.framework.common.util.date.DateUtils.FORMAT_YEAR_MONTH_DAY_HOUR_MINUTE_SECOND;

@Schema(description = "管理后台 - 酒店制卡记录分页 Request VO")
@Data
public class CardRecordPageReqVO extends PageParam {

    @Schema(description = "酒店id", example = "10845")
    private Long storeId;

    @Schema(description = "入住单ID", example = "16955")
    private Long orderId;

    @Schema(description = "订单号/入住单ID查询关键字", example = "DD202606110001")
    private String orderKeyword;

    @Schema(hidden = true)
    private Collection<Long> orderIds;

    @Schema(description = "房间ID", example = "23340")
    private Long roomId;

    @Schema(description = "房间号查询关键字", example = "801")
    private String roomNo;

    @Schema(hidden = true)
    private Collection<Long> roomIds;

    @Schema(description = "卡号")
    private String cardNumber;

    @Schema(description = "类型（nfc/写卡器）", example = "写卡器发卡")
    private String type;

    @Schema(description = "有效截止时间：房卡可使用的截止时间，不是操作时间")
    @DateTimeFormat(pattern = FORMAT_YEAR_MONTH_DAY_HOUR_MINUTE_SECOND)
    private LocalDateTime[] validTime;

    @Schema(description = "操作时间/发卡记录创建时间")
    @DateTimeFormat(pattern = FORMAT_YEAR_MONTH_DAY_HOUR_MINUTE_SECOND)
    private LocalDateTime[] createTime;

    @Schema(description = "基ID", example = "12927")
    private String baseId;

    @Schema(description = "命令")
    private String cmd;

    @Schema(description = "状态（0=已过期，1=生效中，2=已重制，3=已失效，4=制卡失败，5=待写卡确认）", example = "1")
    private Integer status;

    @Schema(description = "更新人，兼容旧查询字段")
    private String updater;

    @Schema(description = "操作人查询关键字，匹配创建人或更新人")
    private String operator;

    @Schema(description = "卡类型/权限（普通卡、应急卡、制作房卡、楼层卡、楼栋卡、通卡/全通卡、离线制客房卡、多卡开门、临时制卡）", example = "制作房卡")
    private String cardType;

    @Schema(description = "卡内容（json格式），仅保留给历史接口兼容，列表页面不展示")
    private String cardContent;

    @Schema(description = "权限（应急开门/普通开门）")
    private String permission;

    @Schema(description = "楼层数组")
    private String floorArr;

    @Schema(description = "楼栋数组")
    private String buildArr;

}
