package com.nexloko.lkl.module.hotel.controller.admin.evaluate.vo;

import cn.idev.excel.annotation.ExcelIgnoreUnannotated;
import cn.idev.excel.annotation.ExcelProperty;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.nexloko.lkl.framework.common.util.date.LocalDateTimeUtils;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;

@Schema(description = "管理后台 - 酒店评价 Response VO")
@Data
@ExcelIgnoreUnannotated
public class EvaluateRespVO {

    @Schema(description = "评价 ID", requiredMode = Schema.RequiredMode.REQUIRED, example = "20628")
    @ExcelProperty("评价ID")
    private Long id;

    @Schema(description = "门店 ID", example = "1609")
    @ExcelProperty("门店ID")
    private Long storeId;

    @Schema(description = "门店名称")
    @ExcelProperty("门店名称")
    private String storeName;

    @Schema(description = "门店编码")
    @ExcelProperty("门店编码")
    private String storeCode;

    @Schema(description = "订单 ID", example = "20613")
    @ExcelProperty("订单ID")
    private Long orderId;

    @Schema(description = "订单编号")
    @ExcelProperty("订单编号")
    private String orderCode;

    @Schema(description = "入住时间")
    @ExcelProperty("入住时间")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    @JsonDeserialize(using = LocalDateTimeUtils.JacksonDeserializer.class)
    @JsonSerialize(using = LocalDateTimeUtils.JacksonSerializer.class)
    private LocalDateTime liveInAt;

    @Schema(description = "预离/退房时间")
    @ExcelProperty("预离/退房时间")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    @JsonDeserialize(using = LocalDateTimeUtils.JacksonDeserializer.class)
    @JsonSerialize(using = LocalDateTimeUtils.JacksonSerializer.class)
    private LocalDateTime liveOutAt;

    @Schema(description = "房间 ID", example = "27895")
    @ExcelProperty("房间ID")
    private Long roomId;

    @Schema(description = "房间名称")
    @ExcelProperty("房间名称")
    private String roomName;

    @Schema(description = "房间序号")
    @ExcelProperty("房间序号")
    private String roomNum;

    @Schema(description = "房间号")
    @ExcelProperty("房间号")
    private String roomNickNum;

    @Schema(description = "楼栋名")
    private String buildName;

    @Schema(description = "提交人手机号码")
    @ExcelProperty("提交人手机号码")
    private String submitPhone;

    @Schema(description = "头像")
    @ExcelProperty("头像")
    private String image;

    @Schema(description = "名称", example = "李四")
    @ExcelProperty("名称")
    private String name;

    @Schema(description = "评价内容")
    @ExcelProperty("评价内容")
    private String content;

    @Schema(description = "是否评价（1=已评价，0=未评价/无效）", example = "1")
    @ExcelProperty("评价状态")
    private Integer status;

    @Schema(description = "评价状态名称")
    @ExcelProperty("评价状态名称")
    private String statusName;

    @Schema(description = "评分（1-5）")
    @ExcelProperty("评分")
    private Integer score;

    @Schema(description = "评价时间")
    @ExcelProperty("评价时间")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    @JsonDeserialize(using = LocalDateTimeUtils.JacksonDeserializer.class)
    @JsonSerialize(using = LocalDateTimeUtils.JacksonSerializer.class)
    private LocalDateTime createTime;

    @Schema(description = "更新时间")
    @ExcelProperty("更新时间")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    @JsonDeserialize(using = LocalDateTimeUtils.JacksonDeserializer.class)
    @JsonSerialize(using = LocalDateTimeUtils.JacksonSerializer.class)
    private LocalDateTime updateTime;

    @Schema(description = "更新人")
    @ExcelProperty("更新人")
    private String updateBy;

    @Schema(description = "创建者")
    @ExcelProperty("创建者")
    private String creator;

    @Schema(description = "更新者")
    @ExcelProperty("更新者")
    private String updater;
}
