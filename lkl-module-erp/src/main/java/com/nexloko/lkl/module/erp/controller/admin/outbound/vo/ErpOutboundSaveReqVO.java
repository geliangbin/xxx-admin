package com.nexloko.lkl.module.erp.controller.admin.outbound.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import javax.validation.constraints.NotNull;
import java.time.LocalDate;
import java.util.List;

@Schema(description = "管理后台 - ERP 出库单创建/修改 Request VO")
@Data
public class ErpOutboundSaveReqVO {

    @Schema(description = "出库单编号", example = "1")
    private Long id;

    @Schema(description = "采购单编号", example = "1")
    private Long purchaseId;

    @Schema(description = "采购单号", example = "PO202301010001")
    private String purchaseNo;

    @Schema(description = "订单编号", example = "1")
    private Long orderId;

    @Schema(description = "订单号", example = "ORD202301010001")
    private String orderNo;

    @Schema(description = "工厂编号", example = "1")
    private Long factoryId;

    @Schema(description = "工厂名称", example = "XX工厂")
    private String factoryName;

    @Schema(description = "出库日期", example = "2023-01-01")
    private LocalDate outboundDate;

    @Schema(description = "出库状态：1-待出库 2-已出库", example = "1")
    private Integer status;

    @Schema(description = "备注", example = "备注信息")
    private String remark;

    @Schema(description = "附件列表")
    private List<String> attachments;

    @Schema(description = "出库明细列表")
    private List<ErpOutboundItemSaveReqVO> items;

    @Data
    public static class ErpOutboundItemSaveReqVO {

        @Schema(description = "明细编号", example = "1")
        private Long id;

        @Schema(description = "产品编号", requiredMode = Schema.RequiredMode.REQUIRED, example = "1")
        @NotNull(message = "产品编号不能为空")
        private Long productId;

        @Schema(description = "产品名称", example = "智能门锁")
        private String productName;

        @Schema(description = "出库数量", requiredMode = Schema.RequiredMode.REQUIRED, example = "10")
        @NotNull(message = "出库数量不能为空")
        private Integer quantity;

    }

}