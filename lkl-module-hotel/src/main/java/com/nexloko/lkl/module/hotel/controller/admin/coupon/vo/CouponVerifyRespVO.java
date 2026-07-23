package com.nexloko.lkl.module.hotel.controller.admin.coupon.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.nexloko.lkl.framework.common.util.date.LocalDateTimeUtils;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

@Schema(description = "权益券公共核销 Response VO")
@Data
@Builder
public class CouponVerifyRespVO {

    @Schema(description = "券ID")
    private Long couponId;

    @Schema(description = "核销记录ID")
    private Long recordId;

    @Schema(description = "核销码")
    private String code;

    @Schema(description = "类型名称")
    private String type;

    @Schema(description = "订单ID")
    private Long orderId;

    @Schema(description = "订单编号")
    private String orderCode;

    @Schema(description = "门店ID")
    private Long storeId;

    @Schema(description = "总数量")
    private Integer number;

    @Schema(description = "本次核销数量")
    private Integer verifyCount;

    @Schema(description = "已核销数量")
    private Integer couponCount;

    @Schema(description = "剩余数量")
    private Integer remainingCount;

    @Schema(description = "使用状态：1=未使用，0=已使用，2=已过期")
    private Integer status;

    @Schema(description = "核销人")
    private String verifyUser;

    @Schema(description = "核销时间")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    @JsonSerialize(using = LocalDateTimeUtils.JacksonSerializer.class)
    private LocalDateTime verifyTime;
}
