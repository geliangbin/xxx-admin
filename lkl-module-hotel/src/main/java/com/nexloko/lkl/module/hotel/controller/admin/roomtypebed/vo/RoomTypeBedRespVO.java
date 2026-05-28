package com.nexloko.lkl.module.hotel.controller.admin.roomtypebed.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.*;
import java.util.*;
import org.springframework.format.annotation.DateTimeFormat;
import java.time.LocalDateTime;
import cn.idev.excel.annotation.*;

@Schema(description = "管理后台 - 房间类型-床位类型关联 Response VO")
@Data
@ExcelIgnoreUnannotated
public class RoomTypeBedRespVO {

    @Schema(description = "id", requiredMode = Schema.RequiredMode.REQUIRED, example = "13381")
    @ExcelProperty("id")
    private Long id;

    @Schema(description = "房间类型关联id", example = "4720")
    @ExcelProperty("房间类型关联id")
    private Long roomTypeId;

    @Schema(description = "床位类型id", example = "31210")
    @ExcelProperty("床位类型id")
    private Long bedTypeId;

    @Schema(description = "床位数")
    @ExcelProperty("床位数")
    private Integer quantity;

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