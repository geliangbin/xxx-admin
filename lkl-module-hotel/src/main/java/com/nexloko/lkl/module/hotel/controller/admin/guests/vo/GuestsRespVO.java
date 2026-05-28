package com.nexloko.lkl.module.hotel.controller.admin.guests.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.*;
import java.util.*;
import org.springframework.format.annotation.DateTimeFormat;
import java.time.LocalDateTime;
import cn.idev.excel.annotation.*;

@Schema(description = "管理后台 - 入住人（客人） Response VO")
@Data
@ExcelIgnoreUnannotated
public class GuestsRespVO {

    @Schema(description = "主键ID", requiredMode = Schema.RequiredMode.REQUIRED, example = "1243")
    @ExcelProperty("主键ID")
    private Long id;

    @Schema(description = "入住订单id", example = "10814")
    @ExcelProperty("入住订单id")
    private Long orderId;

    @Schema(description = "姓名", example = "王五")
    @ExcelProperty("姓名")
    private String name;

    @Schema(description = "手机号")
    @ExcelProperty("手机号")
    private String phone;

    @Schema(description = "身份证或其他身份证明编号")
    @ExcelProperty("身份证或其他身份证明编号")
    private String idNumber;

    @Schema(description = "实际入住时间")
    @ExcelProperty("实际入住时间")
    private LocalDateTime liveInAt;

    @Schema(description = "实际离店时间")
    @ExcelProperty("实际离店时间")
    private LocalDateTime liveOutAt;

    @Schema(description = "客人状态：0=未到, 1=已入住, 2=已离店", example = "1")
    @ExcelProperty("客人状态：0=未到, 1=已入住, 2=已离店")
    private Boolean status;

    @Schema(description = "是否主入住人（用于联系、账单等）")
    @ExcelProperty("是否主入住人（用于联系、账单等）")
    private Boolean isMain;

    @Schema(description = "删除标志（0代表存在 2代表删除）")
    @ExcelProperty("删除标志（0代表存在 2代表删除）")
    private String delFlag;

    @Schema(description = "创建者")
    @ExcelProperty("创建者")
    private String createBy;

    @Schema(description = "创时间")
    @ExcelProperty("创时间")
    private LocalDateTime createTime;

    @Schema(description = "更新者")
    @ExcelProperty("更新者")
    private String updateBy;

    @Schema(description = "备注", example = "你猜")
    @ExcelProperty("备注")
    private String remark;

}