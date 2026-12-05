package com.nexloko.lkl.module.erp.controller.admin.finance.account.vo;

import cn.idev.excel.annotation.ExcelProperty;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;

@Schema(description = "管理后台 - ERP 账户 Response VO")
@Data
public class ErpFinanceAccountRespVO {

    @ExcelProperty("账户编号")
    @Schema(description = "账户编号", requiredMode = Schema.RequiredMode.REQUIRED, example = "1")
    private Long id;

    @ExcelProperty("账户名称")
    @Schema(description = "账户名称", requiredMode = Schema.RequiredMode.REQUIRED, example = "工商银行")
    private String name;

    @ExcelProperty("账户编号")
    @Schema(description = "账户编号", example = "ICBC001")
    private String no;

    @ExcelProperty("备注")
    @Schema(description = "备注", example = "备注信息")
    private String remark;

    @ExcelProperty("开启状态")
    @Schema(description = "开启状态", requiredMode = Schema.RequiredMode.REQUIRED, example = "0")
    private Integer status;

    @ExcelProperty("排序")
    @Schema(description = "排序", requiredMode = Schema.RequiredMode.REQUIRED, example = "1")
    private Integer sort;

    @ExcelProperty("是否默认")
    @Schema(description = "是否默认", requiredMode = Schema.RequiredMode.REQUIRED, example = "false")
    private Boolean defaultStatus;

    @ExcelProperty("创建时间")
    @Schema(description = "创建时间", requiredMode = Schema.RequiredMode.REQUIRED)
    private LocalDateTime createTime;

}