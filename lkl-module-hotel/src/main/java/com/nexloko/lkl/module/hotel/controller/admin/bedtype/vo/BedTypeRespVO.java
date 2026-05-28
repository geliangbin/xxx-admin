package com.nexloko.lkl.module.hotel.controller.admin.bedtype.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.*;
import java.util.*;
import java.math.BigDecimal;
import org.springframework.format.annotation.DateTimeFormat;
import java.time.LocalDateTime;
import cn.idev.excel.annotation.*;

@Schema(description = "管理后台 - 床位类型 Response VO")
@Data
@ExcelIgnoreUnannotated
public class BedTypeRespVO {

    @Schema(description = "id", requiredMode = Schema.RequiredMode.REQUIRED, example = "20452")
    @ExcelProperty("id")
    private Long id;

    @Schema(description = "床位名称（如：单人床、双人床)", example = "王五")
    @ExcelProperty("床位名称（如：单人床、双人床)")
    private String name;

    @Schema(description = "床位宽度")
    @ExcelProperty("床位宽度")
    private BigDecimal width;

    @Schema(description = "描述", example = "随便")
    @ExcelProperty("描述")
    private String description;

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

    @Schema(description = "备注", example = "随便")
    @ExcelProperty("备注")
    private String remark;

}