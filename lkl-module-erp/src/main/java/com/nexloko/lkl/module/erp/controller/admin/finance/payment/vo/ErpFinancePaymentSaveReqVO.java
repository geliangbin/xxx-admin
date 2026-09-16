package com.nexloko.lkl.module.erp.controller.admin.finance.payment.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import javax.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

@Schema(description = "管理后台 - ERP 付款单创建/修改 Request VO")
@Data
public class ErpFinancePaymentSaveReqVO {

    @Schema(description = "付款单编号", example = "1")
    private Long id;

    @Schema(description = "供应商编号", requiredMode = Schema.RequiredMode.REQUIRED, example = "1")
    @NotNull(message = "供应商编号不能为空")
    private Long supplierId;

    @Schema(description = "采购单编号", example = "1")
    private Long purchaseId;

    @Schema(description = "采购单号", example = "CG202301010001")
    private String purchaseNo;

    @Schema(description = "付款账户编号", requiredMode = Schema.RequiredMode.REQUIRED, example = "1")
    @NotNull(message = "付款账户编号不能为空")
    private Long accountId;

    @Schema(description = "付款日期", requiredMode = Schema.RequiredMode.REQUIRED, example = "2023-01-01")
    @NotNull(message = "付款日期不能为空")
    private LocalDate paymentDate;

    @Schema(description = "付款金额", requiredMode = Schema.RequiredMode.REQUIRED, example = "100")
    @NotNull(message = "付款金额不能为空")
    private BigDecimal price;

    @Schema(description = "备注", example = "备注信息")
    private String remark;

    @Schema(description = "附件列表")
    private List<String> attachments;

}
