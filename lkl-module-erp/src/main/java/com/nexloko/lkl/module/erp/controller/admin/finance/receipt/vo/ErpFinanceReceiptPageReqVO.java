package com.nexloko.lkl.module.erp.controller.admin.finance.receipt.vo;

import com.nexloko.lkl.framework.common.pojo.PageParam;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDate;
import java.time.LocalDateTime;

import static com.nexloko.lkl.framework.common.util.date.DateUtils.FORMAT_YEAR_MONTH_DAY_HOUR_MINUTE_SECOND;

@Schema(description = "管理后台 - ERP 收款单分页 Request VO")
@Data
@NoArgsConstructor
@EqualsAndHashCode(callSuper = true)
public class ErpFinanceReceiptPageReqVO extends PageParam {

    @Schema(description = "收款单号", example = "RK202301010001")
    private String no;

    @Schema(description = "客户编号", example = "1")
    private Long customerId;

    @Schema(description = "销售订单编号", example = "1")
    private Long orderId;

    @Schema(description = "收款账户编号", example = "1")
    private Long accountId;

    @Schema(description = "状态", example = "0")
    private Integer status;

    @Schema(description = "收款日期", example = "[2022-07-01, 2022-07-31]")
    @DateTimeFormat(pattern = "yyyy-MM-dd")
    private LocalDate[] receiptDate;

    @Schema(description = "创建时间", example = "[2022-07-01 00:00:00, 2022-07-01 23:59:59]")
    @DateTimeFormat(pattern = FORMAT_YEAR_MONTH_DAY_HOUR_MINUTE_SECOND)
    private LocalDateTime[] createTime;

}
