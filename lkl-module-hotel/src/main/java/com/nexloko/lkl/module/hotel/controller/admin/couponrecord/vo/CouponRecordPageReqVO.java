package com.nexloko.lkl.module.hotel.controller.admin.couponrecord.vo;

import com.nexloko.lkl.framework.common.pojo.PageParam;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDateTime;

import static com.nexloko.lkl.framework.common.util.date.DateUtils.FORMAT_YEAR_MONTH_DAY_HOUR_MINUTE_SECOND;

@Schema(description = "管理后台 - 权益券核销记录分页 Request VO")
@Data
public class CouponRecordPageReqVO extends PageParam {

    @Schema(description = "券ID")
    private Long couponId;

    @Schema(description = "券类型ID")
    private Long typeId;

    @Schema(description = "类型名称")
    private String type;

    @Schema(description = "核销码")
    private String code;

    @Schema(description = "订单ID")
    private Long orderId;

    @Schema(description = "订单编号")
    private String orderCode;

    @Schema(description = "门店ID")
    private Long storeId;

    @Schema(description = "核销人")
    private String verifyUser;

    @Schema(description = "核销来源：1=PC后台，2=B端小程序，3=C端/其它")
    private Integer verifySource;

    @Schema(description = "核销时间")
    @DateTimeFormat(pattern = FORMAT_YEAR_MONTH_DAY_HOUR_MINUTE_SECOND)
    private LocalDateTime[] verifyTime;
}
