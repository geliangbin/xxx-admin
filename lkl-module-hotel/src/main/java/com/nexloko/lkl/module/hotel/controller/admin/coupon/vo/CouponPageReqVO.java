package com.nexloko.lkl.module.hotel.controller.admin.coupon.vo;

import lombok.*;
import java.util.*;
import io.swagger.v3.oas.annotations.media.Schema;
import com.nexloko.lkl.framework.common.pojo.PageParam;
import org.springframework.format.annotation.DateTimeFormat;
import java.time.LocalDateTime;

import static com.nexloko.lkl.framework.common.util.date.DateUtils.FORMAT_YEAR_MONTH_DAY_HOUR_MINUTE_SECOND;

@Schema(description = "管理后台 - 核销劵分页 Request VO")
@Data
public class CouponPageReqVO extends PageParam {

    @Schema(description = "类型id", example = "20765")
    private Integer typeId;

    @Schema(description = "类型（早餐劵，下午茶）", example = "1")
    private String type;

    @Schema(description = "开始时间")
    @DateTimeFormat(pattern = FORMAT_YEAR_MONTH_DAY_HOUR_MINUTE_SECOND)
    private LocalDateTime[] beginTime;

    @Schema(description = "截止时间")
    @DateTimeFormat(pattern = FORMAT_YEAR_MONTH_DAY_HOUR_MINUTE_SECOND)
    private LocalDateTime[] endTime;

    @Schema(description = "使用状态（1=未使用，0=已使用）", example = "1")
    private Boolean status;

    @Schema(description = "创建时间")
    @DateTimeFormat(pattern = FORMAT_YEAR_MONTH_DAY_HOUR_MINUTE_SECOND)
    private LocalDateTime[] createTime;

    @Schema(description = "入住id", example = "30465")
    private Long orderId;

    @Schema(description = "酒店id", example = "10083")
    private Long storeId;

    @Schema(description = "数量")
    private Integer number;

    @Schema(description = "核销码")
    private String code;

    @Schema(description = "核销人")
    private String updateBy;

    @Schema(description = "核销数量", example = "9227")
    private Integer couponCount;

}