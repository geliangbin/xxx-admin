package com.nexloko.lkl.module.hotel.controller.admin.orderguest.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.*;
import java.util.*;
import org.springframework.format.annotation.DateTimeFormat;
import java.time.LocalDateTime;
import cn.idev.excel.annotation.*;

@Schema(description = "管理后台 - 入住单-客人关联 Response VO")
@Data
@ExcelIgnoreUnannotated
public class OrderGuestRespVO {

    @Schema(description = "主键ID", requiredMode = Schema.RequiredMode.REQUIRED, example = "9111")
    @ExcelProperty("主键ID")
    private Long id;

    @Schema(description = "入住单ID，关联 h_live_order.id", requiredMode = Schema.RequiredMode.REQUIRED, example = "24395")
    @ExcelProperty("入住单ID，关联 h_live_order.id")
    private Long orderId;

    @Schema(description = "客人ID，关联 h_guests.id", requiredMode = Schema.RequiredMode.REQUIRED, example = "18534")
    @ExcelProperty("客人ID，关联 h_guests.id")
    private Long guestId;

    @Schema(description = "实际入住时间")
    @ExcelProperty("实际入住时间")
    private LocalDateTime liveInAt;

    @Schema(description = "实际离店时间")
    @ExcelProperty("实际离店时间")
    private LocalDateTime liveOutAt;

    @Schema(description = "客人状态：0=未到, 1=已入住, 2=已离店", example = "2")
    @ExcelProperty("客人状态：0=未到, 1=已入住, 2=已离店")
    private Boolean status;

    @Schema(description = "是否主入住人（用于联系、账单等）")
    @ExcelProperty("是否主入住人（用于联系、账单等）")
    private Boolean isMain;

}