package com.nexloko.lkl.module.erp.controller.admin.finance.account.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import javax.validation.constraints.NotEmpty;
import javax.validation.constraints.NotNull;

@Schema(description = "管理后台 - ERP 账户创建/修改 Request VO")
@Data
public class ErpFinanceAccountSaveReqVO {

    @Schema(description = "账户编号", example = "1")
    private Long id;

    @Schema(description = "账户名称", requiredMode = Schema.RequiredMode.REQUIRED, example = "工商银行")
    @NotEmpty(message = "账户名称不能为空")
    private String name;

    @Schema(description = "账户编号", example = "ICBC001")
    private String no;

    @Schema(description = "备注", example = "备注信息")
    private String remark;

    @Schema(description = "开启状态", requiredMode = Schema.RequiredMode.REQUIRED, example = "0")
    @NotNull(message = "开启状态不能为空")
    private Integer status;

    @Schema(description = "排序", requiredMode = Schema.RequiredMode.REQUIRED, example = "1")
    @NotNull(message = "排序不能为空")
    private Integer sort;

    @Schema(description = "是否默认", requiredMode = Schema.RequiredMode.REQUIRED, example = "false")
    @NotNull(message = "是否默认不能为空")
    private Boolean defaultStatus;

}
