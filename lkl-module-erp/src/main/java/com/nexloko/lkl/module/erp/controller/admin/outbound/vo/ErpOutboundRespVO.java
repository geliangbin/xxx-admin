package com.nexloko.lkl.module.erp.controller.admin.outbound.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import javax.validation.constraints.NotNull;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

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

    @Schema(description = "订单编号", example = "1")
    private Long orderId;

    @Schema(description = "订单号", example = "ORD202301010001")
    private String orderNo;

    @Schema(description = "所属酒店编号（h_store.id）", example = "1")
    private Long storeId;

    @Schema(description = "所属酒店名称", example = "XX酒店")
    private String storeName;

    @Schema(description = "出库日期", example = "2023-01-01")
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate outboundDate;

    @Schema(description = "出库状态：1-待出库 2-已出库 3-已取消", example = "1")
    private Integer status;

    @Schema(description = "备注", example = "备注信息")
    private String remark;

    @Schema(description = "附件列表")
    private List<String> attachments;

    @Schema(description = "创建时间", requiredMode = Schema.RequiredMode.REQUIRED)
    private LocalDateTime createTime;

}