package com.nexloko.lkl.module.hotel.controller.admin.liveorder.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.nexloko.lkl.framework.common.util.date.LocalDateTimeUtils;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.*;
import java.util.*;
import org.springframework.format.annotation.DateTimeFormat;
import java.time.LocalDateTime;
import cn.idev.excel.annotation.*;

@Schema(description = "管理后台 - 入住单 Response VO")
@Data
@ExcelIgnoreUnannotated
public class LiveOrderRespVO {

    @Schema(description = "主键ID", requiredMode = Schema.RequiredMode.REQUIRED, example = "32573")
    @ExcelProperty("主键ID")
    private Long id;

    @Schema(description = "订单编号")
    @ExcelProperty("订单编号")
    private String code;

    @Schema(description = "门店ID", requiredMode = Schema.RequiredMode.REQUIRED, example = "32424")
    @ExcelProperty("门店ID")
    private Long storeId;

    @Schema(description = "房间ID", requiredMode = Schema.RequiredMode.REQUIRED, example = "15779")
    @ExcelProperty("房间ID")
    private Long roomId;

    @Schema(description = "入住状态 0:未知 1:入住中 2:已退房", requiredMode = Schema.RequiredMode.REQUIRED, example = "1")
    @ExcelProperty("入住状态 0:未知 1:入住中 2:已退房")
    private Integer status;

    @Schema(description = "入住时间", requiredMode = Schema.RequiredMode.REQUIRED)
    @ExcelProperty("入住时间")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    @JsonDeserialize(using = LocalDateTimeUtils.JacksonDeserializer.class)
    @JsonSerialize(using = LocalDateTimeUtils.JacksonSerializer.class)
    private LocalDateTime liveInAt;

    @Schema(description = "退房时间", requiredMode = Schema.RequiredMode.REQUIRED)
    @ExcelProperty("退房时间")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    @JsonDeserialize(using = LocalDateTimeUtils.JacksonDeserializer.class)
    @JsonSerialize(using = LocalDateTimeUtils.JacksonSerializer.class)
    private LocalDateTime liveOutAt;

    @Schema(description = "原订单ID（用于换房关联）", example = "28447")
    @ExcelProperty("原订单ID（用于换房关联）")
    private Long originalOrderId;

    @Schema(description = "是否被换房替代：0=否, 1=是")
    @ExcelProperty("是否被换房替代：0=否, 1=是")
    private Integer isReplaced;

    @Schema(description = "删除标志（0代表存在 2代表删除）")
    @ExcelProperty("删除标志（0代表存在 2代表删除）")
    private String delFlag;

    @Schema(description = "创建者")
    @ExcelProperty("创建者")
    private String creator;

    @Schema(description = "创时间")
    @ExcelProperty("创时间")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    @JsonDeserialize(using = LocalDateTimeUtils.JacksonDeserializer.class)
    @JsonSerialize(using = LocalDateTimeUtils.JacksonSerializer.class)
    private LocalDateTime createTime;

    @Schema(description = "更新者")
    @ExcelProperty("更新者")
    private String updater;

    @Schema(description = "备注", example = "随便")
    @ExcelProperty("备注")
    private String remark;

}