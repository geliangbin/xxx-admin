package com.nexloko.lkl.module.erp.controller.admin.finance.account.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;

@Schema(description = "管理后台 - ERP 账户 Response VO")
@Data
public class ErpFinanceAccountRespVO {

    @Schema(description = "账户编号", requiredMode = Schema.RequiredMode.REQUIRED, example = "1")
    private Long id;

    @Schema(description = "账户名称", requiredMode = Schema.RequiredMode.REQUIRED, example = "工商银行")
    private String name;

    @Schema(description = "账户编号", example = "ICBC001")
    private String no;

    @Schema(description = "备注", example = "备注信息")
    private String remark;

    @Schema(description = "开启状态", requiredMode = Schema.RequiredMode.REQUIRED, example = "0")
    private Integer status;

    @Schema(description = "排序", requiredMode = Schema.RequiredMode.REQUIRED, example = "1")
    private Integer sort;

    @Schema(description = "是否默认", requiredMode = Schema.RequiredMode.REQUIRED, example = "false")
    private Boolean defaultStatus;

    @Schema(description = "创建时间", requiredMode = Schema.RequiredMode.REQUIRED)
    private LocalDateTime createTime;

}
