package com.nexloko.lkl.module.erp.controller.admin.purchase.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import javax.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Schema(description = "管理后台 - ERP 采购单 Response VO")
@Data
public class ErpPurchaseRespVO {

    @Schema(description = "采购单编号", requiredMode = Schema.RequiredMode.REQUIRED, example = "1")
    private Long id;

    @Schema(description = "采购单号", requiredMode = Schema.RequiredMode.REQUIRED, example = "PO202301010001")
    private String purchaseNo;

    @Schema(description = "订单编号", example = "1")
    private Long orderId;

    @Schema(description = "订单号", example = "ORD202301010001")
    private String orderNo;

    @Schema(description = "工厂编号", example = "1")
    private Long factoryId;

    @Schema(description = "工厂名称", example = "XX工厂")
    private String factoryName;

    @Schema(description = "采购日期", example = "2023-01-01")
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate purchaseDate;

    @Schema(description = "预计交货日期", example = "2023-01-10")
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate expectedDeliveryDate;

    @Schema(description = "采购总金额", example = "5000")
    private BigDecimal totalAmount;

    @Schema(description = "采购状态：1-待确认 2-已确认 3-生产中 4-已发货 5-已完成", example = "1")
    private Integer status;

    @Schema(description = "备注", example = "备注信息")
    private String remark;

    @Schema(description = "附件列表")
    private List<String> attachments;

    @Schema(description = "创建时间", requiredMode = Schema.RequiredMode.REQUIRED)
    private LocalDateTime createTime;

}