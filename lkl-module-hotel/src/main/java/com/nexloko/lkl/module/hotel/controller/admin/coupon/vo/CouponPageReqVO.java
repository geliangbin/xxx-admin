package com.nexloko.lkl.module.hotel.controller.admin.coupon.vo;

import com.nexloko.lkl.framework.common.pojo.PageParam;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDateTime;

import static com.nexloko.lkl.framework.common.util.date.DateUtils.FORMAT_YEAR_MONTH_DAY_HOUR_MINUTE_SECOND;

@Schema(description = "管理后台 - 权益券分页 Request VO")
@Data
public class CouponPageReqVO extends PageParam {

    @Schema(description = "类型ID", example = "20765")
    private Long typeId;

    @Schema(description = "类型名称", example = "早餐券")
    private String type;

    @Schema(description = "开始时间")
    @DateTimeFormat(pattern = FORMAT_YEAR_MONTH_DAY_HOUR_MINUTE_SECOND)
    private LocalDateTime[] beginTime;

    @Schema(description = "截止时间")
    @DateTimeFormat(pattern = FORMAT_YEAR_MONTH_DAY_HOUR_MINUTE_SECOND)
    private LocalDateTime[] endTime;

    @Schema(description = "使用状态：1=未使用，0=已使用，2=已过期", example = "1")
    private Integer status;

    @Schema(description = "创建时间")
    @DateTimeFormat(pattern = FORMAT_YEAR_MONTH_DAY_HOUR_MINUTE_SECOND)
    private LocalDateTime[] createTime;

    @Schema(description = "入住订单ID", example = "30465")
    private Long orderId;

    @Schema(description = "入住订单编号", example = "RZ2026072100000388")
    private String orderCode;

    @Schema(description = "住客手机号", example = "13800138000")
    private String phone;

    @Schema(description = "所属门店ID", example = "10083")
    private Long storeId;

    @Schema(description = "核销码")
    private String code;

    @Schema(description = "核销人")
    private String verifyUser;

    /** 兼容旧前端 queryParams.updater */
    @Schema(description = "核销人，兼容旧字段 updater")
    private String updater;

    @Schema(description = "核销数量", example = "1")
    private Integer couponCount;
}
