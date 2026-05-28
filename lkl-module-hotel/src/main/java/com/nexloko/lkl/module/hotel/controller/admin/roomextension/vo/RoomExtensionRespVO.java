package com.nexloko.lkl.module.hotel.controller.admin.roomextension.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.*;
import java.util.*;
import org.springframework.format.annotation.DateTimeFormat;
import java.time.LocalDateTime;
import cn.idev.excel.annotation.*;

@Schema(description = "管理后台 - 续房 Response VO")
@Data
@ExcelIgnoreUnannotated
public class RoomExtensionRespVO {

    @Schema(description = "序号", requiredMode = Schema.RequiredMode.REQUIRED, example = "28863")
    @ExcelProperty("序号")
    private Long id;

    @Schema(description = "类型（1=续住，2=预约清洁，3=换房，4=送物，5=开发票，6=退房）", example = "2")
    @ExcelProperty("类型（1=续住，2=预约清洁，3=换房，4=送物，5=开发票，6=退房）")
    private Boolean type;

    @Schema(description = "酒店id", example = "14625")
    @ExcelProperty("酒店id")
    private Long storeId;

    @Schema(description = "入住订单id", example = "13453")
    @ExcelProperty("入住订单id")
    private Long orderId;

    @Schema(description = "房间id", example = "24845")
    @ExcelProperty("房间id")
    private Long roomId;

    @Schema(description = "提交人手机号码")
    @ExcelProperty("提交人手机号码")
    private String submitPhone;

    @Schema(description = "入住时间")
    @ExcelProperty("入住时间")
    private LocalDateTime beginTime;

    @Schema(description = "结束入住时间")
    @ExcelProperty("结束入住时间")
    private LocalDateTime endTime;

    @Schema(description = "续住时间")
    @ExcelProperty("续住时间")
    private LocalDateTime extendStayTime;

    @Schema(description = "备注", example = "随便")
    @ExcelProperty("备注")
    private String remark;

    @Schema(description = "创建时间")
    @ExcelProperty("创建时间")
    private LocalDateTime createTime;

    @Schema(description = "续住状态（0=待处理, 1=已通过, 2=已拒绝, 3=已取消）", example = "2")
    @ExcelProperty("续住状态（0=待处理, 1=已通过, 2=已拒绝, 3=已取消）")
    private Boolean status;

    @Schema(description = "处理人")
    @ExcelProperty("处理人")
    private String updateBy;

    @Schema(description = "原因", example = "不对")
    @ExcelProperty("原因")
    private String reason;

    @Schema(description = "存储各类型特有参数")
    @ExcelProperty("存储各类型特有参数")
    private String arguments;

    @Schema(description = "发票id", example = "20823")
    @ExcelProperty("发票id")
    private Long billId;

}