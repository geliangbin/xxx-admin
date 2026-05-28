package com.nexloko.lkl.module.hotel.controller.admin.coupon.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.nexloko.lkl.framework.common.util.date.LocalDateTimeUtils;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.*;
import java.util.*;
import org.springframework.format.annotation.DateTimeFormat;
import java.time.LocalDateTime;
import cn.idev.excel.annotation.*;

@Schema(description = "管理后台 - 核销劵 Response VO")
@Data
@ExcelIgnoreUnannotated
public class CouponRespVO {

    @Schema(description = "序号", requiredMode = Schema.RequiredMode.REQUIRED, example = "4491")
    @ExcelProperty("序号")
    private Long id;

    @Schema(description = "类型id", example = "20765")
    @ExcelProperty("类型id")
    private Integer typeId;

    @Schema(description = "类型（早餐劵，下午茶）", example = "1")
    @ExcelProperty("类型（早餐劵，下午茶）")
    private String type;


    @Schema(description = "开始时间")
    @ExcelProperty("开始时间")
    @JsonSerialize(using = LocalDateTimeUtils.JacksonSerializer.class)
    private LocalDateTime beginTime;

    @Schema(description = "截止时间")
    @ExcelProperty("截止时间")
    @JsonSerialize(using = LocalDateTimeUtils.JacksonSerializer.class)
    private LocalDateTime endTime;


    @Schema(description = "使用状态（1=未使用，0=已使用）", example = "1")
    @ExcelProperty("使用状态（1=未使用，0=已使用）")
    private Boolean status;

    @Schema(description = "创建时间")
    @ExcelProperty("创建时间")
    private LocalDateTime createTime;

    @Schema(description = "入住id", example = "30465")
    @ExcelProperty("入住id")
    private Long orderId;

    @Schema(description = "酒店id", example = "10083")
    @ExcelProperty("酒店id")
    private Long storeId;

    @Schema(description = "数量")
    @ExcelProperty("数量")
    private Integer number;

    @Schema(description = "核销码")
    @ExcelProperty("核销码")
    private String code;

    @Schema(description = "核销人")
    @ExcelProperty("核销人")
    private LocalDateTime updateBy;

    @Schema(description = "核销数量", example = "9227")
    @ExcelProperty("核销数量")
    private Integer couponCount;

}