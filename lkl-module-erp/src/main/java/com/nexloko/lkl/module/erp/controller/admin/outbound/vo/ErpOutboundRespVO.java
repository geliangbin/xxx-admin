package com.nexloko.lkl.module.erp.controller.admin.outbound.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import javax.validation.constraints.NotNull;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Schema(description = "管理后台 - ERP 出库单 Response VO")
@Data
public class ErpOutboundRespVO {

    @Schema(description = "出库单编号", requiredMode = Schema.RequiredMode.REQUIRED, example = "1")
    private Long id;

    @Schema(description = "出库单号", requiredMode = Schema.RequiredMode.REQUIRED, example = "OB202301010001")
    private String outboundNo;

    @Schema(description = "采购单编号", example = "1")
    private Long purchaseId;

    @Schema(description = "采购单号", example = "PO202301010001")
    private String purchaseNo;

    @Schema(description = "出库日期", example = "2023-01-01")
    private LocalDate outboundDate;

    @Schema(description = "出库状态：1-待出库 2-已出库", example = "1")
    private Integer status;

    @Schema(description = "备注", example = "备注信息")
    private String remark;

    @Schema(description = "创建时间", requiredMode = Schema.RequiredMode.REQUIRED)
    private LocalDateTime createTime;

}