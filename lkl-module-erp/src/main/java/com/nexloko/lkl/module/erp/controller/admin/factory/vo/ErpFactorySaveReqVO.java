package com.nexloko.lkl.module.erp.controller.admin.factory.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;

@Schema(description = "管理后台 - ERP 工厂创建/修改 Request VO")
@Data
public class ErpFactorySaveReqVO {

    @Schema(description = "工厂编号", example = "1")
    private Long id;

    @Schema(description = "工厂名称", requiredMode = Schema.RequiredMode.REQUIRED, example = "XX工厂")
    @NotBlank(message = "工厂名称不能为空")
    private String name;

    @Schema(description = "联系人", example = "张三")
    private String contact;

    @Schema(description = "联系电话", example = "13800138000")
    private String phone;

    @Schema(description = "状态", requiredMode = Schema.RequiredMode.REQUIRED, example = "1")
    @NotNull(message = "状态不能为空")
    private Integer status;

    @Schema(description = "备注", example = "备注信息")
    private String remark;

}