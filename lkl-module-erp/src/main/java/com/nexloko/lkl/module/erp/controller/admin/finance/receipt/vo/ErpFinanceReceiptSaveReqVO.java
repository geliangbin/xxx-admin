package com.nexloko.lkl.module.erp.controller.admin.finance.receipt.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import javax.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

@Schema(description = "管理后台 - ERP 收款单创建/修改 Request VO")
@Data
public class ErpFinanceReceiptSaveReqVO {

    @Schema(description = "收款单编号", example = "1")
    private Long id;

    @Schema(description = "客户编号", requiredMode = Schema.RequiredMode.REQUIRED, example = "1")
    @NotNull(message = "客户编号不能为空")
    private Long customerId;

    @Schema(description = "销售订单编号", example = "1")
    private Long orderId;

    @Schema(description = "销售订单号", example = "ORD202301010001")
    private String orderNo;

    @Schema(description = "收款账户编号", requiredMode = Schema.RequiredMode.REQUIRED, example = "1")
    @NotNull(message = "收款账户编号不能为空")
    private Long accountId;

    @Schema(description = "收款日期", requiredMode = Schema.RequiredMode.REQUIRED, example = "2023-01-01")
    @NotNull(message = "收款日期不能为空")
    private LocalDate receiptDate;

    @Schema(description = "收款金额", requiredMode = Schema.RequiredMode.REQUIRED, example = "100")
    @NotNull(message = "收款金额不能为空")
    private BigDecimal price;

    @Schema(description = "备注", example = "备注信息")
    private String remark;

    @Schema(description = "附件列表")
    private List<String> attachments;

}
