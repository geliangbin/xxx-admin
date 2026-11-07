package com.nexloko.lkl.module.erp.controller.admin.supplier.vo;

import cn.idev.excel.annotation.ExcelProperty;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;

@Schema(description = "管理后台 - ERP 供应商 Response VO")
@Data
public class ErpSupplierRespVO {

    @ExcelProperty("供应商编号")
    @Schema(description = "供应商编号", requiredMode = Schema.RequiredMode.REQUIRED, example = "1")
    private Long id;

    @ExcelProperty("供应商名称")
    @Schema(description = "供应商名称", requiredMode = Schema.RequiredMode.REQUIRED, example = "XX供应商")
    private String name;

    @ExcelProperty("联系人")
    @Schema(description = "联系人", example = "张三")
    private String contact;

    @ExcelProperty("联系电话")
    @Schema(description = "联系电话", example = "13800138000")
    private String phone;

    @ExcelProperty("地址")
    @Schema(description = "地址", example = "XX市XX区XX路XX号")
    private String address;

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