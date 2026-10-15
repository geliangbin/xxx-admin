package com.nexloko.lkl.module.hotel.controller.admin.coupon.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.nexloko.lkl.framework.common.util.date.LocalDateTimeUtils;
import cn.idev.excel.annotation.ExcelIgnoreUnannotated;
import cn.idev.excel.annotation.ExcelProperty;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;

@Schema(description = "管理后台 - 权益券 Response VO")
@Data
@ExcelIgnoreUnannotated
public class CouponRespVO {

    @Schema(description = "序号", example = "4491")
    @ExcelProperty("序号")
    private Long id;

    @Schema(description = "类型ID", example = "20765")
    @ExcelProperty("类型ID")
    private Long typeId;

    @Schema(description = "类型名称", example = "早餐券")
    @ExcelProperty("类型名称")
    private String type;

    @Schema(description = "开始时间")
    @ExcelProperty("开始时间")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    @JsonSerialize(using = LocalDateTimeUtils.JacksonSerializer.class)
    private LocalDateTime beginTime;

    @Schema(description = "截止时间")
    @ExcelProperty("截止时间")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    @JsonSerialize(using = LocalDateTimeUtils.JacksonSerializer.class)
    private LocalDateTime endTime;

    @Schema(description = "使用状态：1=未使用，0=已使用，2=已过期", example = "1")
    @ExcelProperty("使用状态")
    private Integer status;

    @Schema(description = "创建时间")
    @ExcelProperty("创建时间")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    @JsonSerialize(using = LocalDateTimeUtils.JacksonSerializer.class)
    private LocalDateTime createTime;

    @Schema(description = "入住订单ID", example = "30465")
    private Long orderId;

    @Schema(description = "入住订单编号", example = "RZ2026072100000388")
    @ExcelProperty("入住订单编号")
    private String orderCode;

    @Schema(description = "住客手机号")
    @ExcelProperty("住客手机号")
    private String phone;

    @Schema(description = "所属门店ID", example = "10083")
    @ExcelProperty("所属门店ID")
    private Long storeId;

    @Schema(description = "所属门店")
    @ExcelProperty("所属门店")
    private String storeName;

    @Schema(description = "发放数量")
    @ExcelProperty("发放数量")
    private Integer number;

    @Schema(description = "已核销数量")
    @ExcelProperty("已核销数量")
    private Integer couponCount;

    @Schema(description = "剩余数量")
    @ExcelProperty("剩余数量")
    private Integer remainingCount;

    @Schema(description = "核销码")
    @ExcelProperty("核销码")
    private String code;

    @Schema(description = "最近一次核销人")
    @ExcelProperty("最近一次核销人")
    private String verifyUser;

    /** 兼容旧前端 prop=updater */
    @Schema(description = "核销人，兼容旧字段 updater")
    private String updater;

    @Schema(description = "最近一次核销时间")
    @ExcelProperty("最近一次核销时间")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    @JsonSerialize(using = LocalDateTimeUtils.JacksonSerializer.class)
    private LocalDateTime verifyTime;

    @Schema(description = "更新时间")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    @JsonSerialize(using = LocalDateTimeUtils.JacksonSerializer.class)
    private LocalDateTime updateTime;

    @Schema(description = "核销来源：1=PC后台，2=B端小程序，3=C端/其它")
    private Integer verifySource;

    @Schema(description = "住客姓名")
    private String guestName;

    @Schema(description = "住客手机号")
    private String guestPhone;

    @Schema(description = "房间")
    private String roomName;

    @Schema(description = "备注")
    @ExcelProperty("备注")
    private String remark;

    @Schema(description = "核销开始时间（格式：HH:mm）")
    private String verifyStartTime;

    @Schema(description = "核销结束时间（格式：HH:mm）")
    private String verifyEndTime;
}