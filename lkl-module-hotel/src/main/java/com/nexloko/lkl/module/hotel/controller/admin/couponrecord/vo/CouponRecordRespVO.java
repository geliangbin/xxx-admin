package com.nexloko.lkl.module.hotel.controller.admin.couponrecord.vo;

import cn.idev.excel.annotation.ExcelIgnoreUnannotated;
import cn.idev.excel.annotation.ExcelProperty;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.nexloko.lkl.framework.common.util.date.LocalDateTimeUtils;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;

@Schema(description = "管理后台 - 权益券核销记录 Response VO")
@Data
@ExcelIgnoreUnannotated
public class CouponRecordRespVO {

    @Schema(description = "记录ID")
    @ExcelProperty("记录ID")
    private Long id;

    @Schema(description = "券ID")
    @ExcelProperty("券ID")
    private Long couponId;

    @Schema(description = "类型ID")
    @ExcelProperty("类型ID")
    private Long typeId;

    @Schema(description = "类型名称")
    @ExcelProperty("类型名称")
    private String type;

    @Schema(description = "核销码")
    @ExcelProperty("核销码")
    private String code;

    @Schema(description = "订单ID")
    private Long orderId;

    @Schema(description = "订单编号")
    @ExcelProperty("订单编号")
    private String orderCode;

    @Schema(description = "门店ID")
    @ExcelProperty("门店ID")
    private Long storeId;

    @Schema(description = "门店名称")
    @ExcelProperty("门店名称")
    private String storeName;

    @Schema(description = "本次核销数量")
    @ExcelProperty("本次核销数量")
    private Integer verifyCount;

    @Schema(description = "核销前已用数量")
    @ExcelProperty("核销前已用数量")
    private Integer beforeCount;

    @Schema(description = "核销后已用数量")
    @ExcelProperty("核销后已用数量")
    private Integer afterCount;

    @Schema(description = "核销人")
    @ExcelProperty("核销人")
    private String verifyUser;

    @Schema(description = "核销时间")
    @ExcelProperty("核销时间")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    @JsonSerialize(using = LocalDateTimeUtils.JacksonSerializer.class)
    private LocalDateTime verifyTime;

    @Schema(description = "核销来源：1=PC后台，2=B端小程序，3=C端/其它")
    @ExcelProperty("核销来源")
    private Integer verifySource;

    @Schema(description = "备注")
    @ExcelProperty("备注")
    private String remark;
}
