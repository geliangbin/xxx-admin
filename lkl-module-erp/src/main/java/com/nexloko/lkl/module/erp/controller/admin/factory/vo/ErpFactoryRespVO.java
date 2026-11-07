package com.nexloko.lkl.module.erp.controller.admin.factory.vo;

import cn.idev.excel.annotation.ExcelProperty;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;

@Schema(description = "管理后台 - ERP 工厂 Response VO")
@Data
public class ErpFactoryRespVO {

    @ExcelProperty("工厂编号")
    @Schema(description = "工厂编号", requiredMode = Schema.RequiredMode.REQUIRED, example = "1")
    private Long id;

    @ExcelProperty("工厂名称")
    @Schema(description = "工厂名称", requiredMode = Schema.RequiredMode.REQUIRED, example = "XX工厂")
    private String name;

    @ExcelProperty("联系人")
    @Schema(description = "联系人", example = "张三")
    private String contact;

    @ExcelProperty("联系电话")
    @Schema(description = "联系电话", example = "13800138000")
    private String phone;

    @ExcelProperty("状态")
    @Schema(description = "状态", requiredMode = Schema.RequiredMode.REQUIRED, example = "1")
    private Integer status;

    @ExcelProperty("备注")
    @Schema(description = "备注", example = "备注信息")
    private String remark;

    @ExcelProperty("创建时间")
    @Schema(description = "创建时间", requiredMode = Schema.RequiredMode.REQUIRED)
    private LocalDateTime createTime;

}