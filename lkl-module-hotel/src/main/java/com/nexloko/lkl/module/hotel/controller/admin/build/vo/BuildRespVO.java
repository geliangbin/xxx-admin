package com.nexloko.lkl.module.hotel.controller.admin.build.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.*;
import java.util.*;
import org.springframework.format.annotation.DateTimeFormat;
import java.time.LocalDateTime;
import cn.idev.excel.annotation.*;

@Schema(description = "管理后台 - 楼栋 Response VO")
@Data
@ExcelIgnoreUnannotated
public class BuildRespVO {

    @Schema(description = "id", requiredMode = Schema.RequiredMode.REQUIRED, example = "8064")
    @ExcelProperty("id")
    private Long id;

    @Schema(description = "所属门店", example = "29263")
    @ExcelProperty("所属门店")
    private Long storeId;

    @Schema(description = "名称", example = "张三")
    @ExcelProperty("名称")
    private String name;

    @Schema(description = "系统唯一编码，固定 6 位十进制数字", example = "004827")
    @ExcelProperty("唯一编码")
    private String code;

    @Schema(description = "楼栋关系映射（对应门锁的，只能1-8栋）")
    @ExcelProperty("楼栋关系映射（对应门锁的，只能1-8栋）")
    private String bitNumber;

    @Schema(description = "描述", example = "你猜")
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

    @Schema(description = "备注", example = "你猜")
    @ExcelProperty("备注")
    private String remark;

}