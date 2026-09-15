package com.nexloko.lkl.module.erp.controller.admin.finance.receipt.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Schema(description = "管理后台 - ERP 收款单 Response VO")
@Data
public class ErpFinanceReceiptRespVO {

    @Schema(description = "收款单编号", requiredMode = Schema.RequiredMode.REQUIRED, example = "1")
    private Long id;

    @Schema(description = "收款单号", requiredMode = Schema.RequiredMode.REQUIRED, example = "RK202301010001")
    private String no;

    @Schema(description = "客户编号", example = "1")
    private Long customerId;

    @Schema(description = "客户名称", example = "张三")
    private String customerName;

    @Schema(description = "销售订单编号", example = "1")
    private Long orderId;

    @Schema(description = "销售订单号", example = "ORD202301010001")
    private String orderNo;

    @Schema(description = "收款账户编号", example = "1")
    private Long accountId;

    @Schema(description = "账户名称", example = "工商银行")
    private String accountName;

    @Schema(description = "收款日期", requiredMode = Schema.RequiredMode.REQUIRED, example = "2023-01-01")
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate receiptDate;

    @Schema(description = "收款金额", requiredMode = Schema.RequiredMode.REQUIRED, example = "100")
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
