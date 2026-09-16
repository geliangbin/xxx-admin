package com.nexloko.lkl.module.erp.controller.admin.finance.payment.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Schema(description = "管理后台 - ERP 付款单 Response VO")
@Data
public class ErpFinancePaymentRespVO {

    @Schema(description = "付款单编号", requiredMode = Schema.RequiredMode.REQUIRED, example = "1")
    private Long id;

    @Schema(description = "付款单号", requiredMode = Schema.RequiredMode.REQUIRED, example = "FK202301010001")
    private String no;

    @Schema(description = "供应商编号", example = "1")
    private Long supplierId;

    @Schema(description = "供应商名称", example = "供应商A")
    private String supplierName;

    @Schema(description = "采购单编号", example = "1")
    private Long purchaseId;

    @Schema(description = "采购单号", example = "CG202301010001")
    private String purchaseNo;

    @Schema(description = "付款账户编号", example = "1")
    private Long accountId;

    @Schema(description = "账户名称", example = "工商银行")
    private String accountName;

    @Schema(description = "付款日期", requiredMode = Schema.RequiredMode.REQUIRED, example = "2023-01-01")
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate paymentDate;

    @Schema(description = "付款金额", requiredMode = Schema.RequiredMode.REQUIRED, example = "100")
    private BigDecimal price;

    @Schema(description = "备注", example = "备注信息")
    private String remark;

    @Schema(description = "状态", requiredMode = Schema.RequiredMode.REQUIRED, example = "0")
    private Integer status;

    @Schema(description = "附件列表")
    private List<String> attachments;

    @Schema(description = "创建时间", requiredMode = Schema.RequiredMode.REQUIRED)
    private LocalDateTime createTime;

}
