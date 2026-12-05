package com.nexloko.lkl.module.hotel.controller.admin.message.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.*;
import java.util.*;
import org.springframework.format.annotation.DateTimeFormat;
import java.time.LocalDateTime;
import cn.idev.excel.annotation.*;

@Schema(description = "管理后台 - 消息列 Response VO")
@Data
@ExcelIgnoreUnannotated
public class MessageRespVO {

    @Schema(description = "序号", requiredMode = Schema.RequiredMode.REQUIRED, example = "21721")
    @ExcelProperty("序号")
    private Long id;

    @Schema(description = "申请表id", example = "8115")
    @ExcelProperty("申请表id")
    private Long requestId;

    @Schema(description = "酒店id", example = "21760")
    @ExcelProperty("酒店id")
    private Long storeId;

    @Schema(description = "入住订单id", example = "19211")
    @ExcelProperty("入住订单id")
    private Long orderId;

    @Schema(description = "用户手机号")
    @ExcelProperty("用户手机号")
    private String phone;

    @Schema(description = "标题")
    @ExcelProperty("标题")
    private String title;

    @Schema(description = "内容")
    @ExcelProperty("内容")
    private String content;

    @Schema(description = "时间")
    @ExcelProperty("时间")
    private LocalDateTime createTime;

    @Schema(description = "类型（1=续住，2=预约清洁，3=换房，4=送物，5=开发票，6=退房）", example = "2")
    @ExcelProperty("类型（1=续住，2=预约清洁，3=换房，4=送物，5=开发票，6=退房）")
    private Boolean type;

    @Schema(description = "状态（0=未读，1=已读）", example = "2")
    @ExcelProperty("状态（0=未读，1=已读）")
    private Boolean status;

    private String targetRole;

}