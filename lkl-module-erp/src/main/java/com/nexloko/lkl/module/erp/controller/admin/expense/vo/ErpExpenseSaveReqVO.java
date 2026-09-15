package com.nexloko.lkl.module.erp.controller.admin.expense.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import javax.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

@Schema(description = "管理后台 - ERP 费用记录创建/修改 Request VO")
@Data
public class ErpExpenseSaveReqVO {

    @Schema(description = "费用编号", example = "1")
    private Long id;

    @Schema(description = "订单编号", example = "1")
    private Long orderId;

    @Schema(description = "订单号", example = "ORD202301010001")
    private String orderNo;

    @Schema(description = "费用类型：1-安装费 2-运输费 3-其他", example = "1")
    private Integer expenseType;

    @Schema(description = "费用金额", example = "100")
    private BigDecimal amount;

    @Schema(description = "费用日期", example = "2023-01-01")
    private LocalDate expenseDate;

    @Schema(description = "费用说明", example = "安装师傅费用")
    private String description;

    @Schema(description = "备注", example = "备注信息")
    private String remark;

    @Schema(description = "附件列表")
    private List<String> attachments;

}