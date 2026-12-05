package com.nexloko.lkl.module.erp.controller.admin.finance.payment.vo;

import com.nexloko.lkl.framework.common.pojo.PageParam;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDate;
import java.time.LocalDateTime;

import static com.nexloko.lkl.framework.common.util.date.DateUtils.FORMAT_YEAR_MONTH_DAY_HOUR_MINUTE_SECOND;

@Schema(description = "管理后台 - ERP 付款单分页 Request VO")
@Data
@NoArgsConstructor
@EqualsAndHashCode(callSuper = true)
public class ErpFinancePaymentPageReqVO extends PageParam {

    @Schema(description = "付款单号", example = "FK202301010001")
    private String no;

    @Schema(description = "供应商编号", example = "1")
    private Long supplierId;

    @Schema(description = "采购单编号", example = "1")
    private Long purchaseId;

    @Schema(description = "所属酒店编号", example = "1")
    private Long storeId;

    @Schema(description = "付款账户编号", example = "1")
    private Long accountId;

    @Schema(description = "状态", example = "0")
    private Integer status;

    @Schema(description = "付款日期", example = "[2022-07-01, 2022-07-31]")
    @DateTimeFormat(pattern = "yyyy-MM-dd")
    private LocalDate[] paymentDate;

    @Schema(description = "创建时间", example = "[2022-07-01 00:00:00, 2022-07-01 23:59:59]")
    @DateTimeFormat(pattern = FORMAT_YEAR_MONTH_DAY_HOUR_MINUTE_SECOND)
    private LocalDateTime[] createTime;

}
