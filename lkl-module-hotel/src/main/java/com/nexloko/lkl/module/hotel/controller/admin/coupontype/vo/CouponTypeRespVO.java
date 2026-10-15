package com.nexloko.lkl.module.hotel.controller.admin.coupontype.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.*;
import java.util.*;
import org.springframework.format.annotation.DateTimeFormat;
import java.time.LocalDateTime;
import cn.idev.excel.annotation.*;

@Schema(description = "管理后台 - 门店级权益券类型 Response VO")
@Data
@ExcelIgnoreUnannotated
public class CouponTypeRespVO {

    @Schema(description = "主键ID", requiredMode = Schema.RequiredMode.REQUIRED, example = "23715")
    @ExcelProperty("主键ID")
    private Long id;

    @Schema(description = "所属门店ID", requiredMode = Schema.RequiredMode.REQUIRED, example = "14299")
    @ExcelProperty("所属门店ID")
    private Long storeId;

    @Schema(description = "类型编码（门店内唯一）", requiredMode = Schema.RequiredMode.REQUIRED)
    @ExcelProperty("类型编码（门店内唯一）")
    private String code;

    @Schema(description = "类型名称", requiredMode = Schema.RequiredMode.REQUIRED, example = "张三")
    @ExcelProperty("类型名称")
    private String name;

    @Schema(description = "描述", example = "随便")
    @ExcelProperty("描述")
    private String description;

    @Schema(description = "排序")
    @ExcelProperty("排序")
    private Integer sort;

    @Schema(description = "1=启用, 0=停用", example = "1")
    @ExcelProperty("1=启用, 0=停用")
    private Integer status;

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

    @Schema(description = "备注", example = "你说的对")
    @ExcelProperty("备注")
    private String remark;

    @Schema(description = "核销开始时间（格式：HH:mm）", example = "06:30")
    @ExcelProperty("核销开始时间")
    private String verifyStartTime;

    @Schema(description = "核销结束时间（格式：HH:mm）", example = "10:30")
    @ExcelProperty("核销结束时间")
    private String verifyEndTime;

}