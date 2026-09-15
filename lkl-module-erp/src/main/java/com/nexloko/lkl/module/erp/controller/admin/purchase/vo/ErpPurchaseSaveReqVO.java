package com.nexloko.lkl.module.erp.controller.admin.purchase.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import javax.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

@Schema(description = "管理后台 - ERP 采购单创建/修改 Request VO")
@Data
public class ErpPurchaseSaveReqVO {

    @Schema(description = "采购单编号", example = "1")
    private Long id;

    @Schema(description = "订单编号", example = "1")
    private Long orderId;

    @Schema(description = "订单号", example = "ORD202301010001")
    private String orderNo;

    @Schema(description = "工厂编号", requiredMode = Schema.RequiredMode.REQUIRED, example = "1")
    @NotNull(message = "工厂编号不能为空")
    private Long factoryId;

    @Schema(description = "工厂名称", example = "XX工厂")
    private String factoryName;

    @Schema(description = "采购日期", example = "2023-01-01")
    private LocalDate purchaseDate;

    @Schema(description = "预计交货日期", example = "2023-01-10")
    private LocalDate expectedDeliveryDate;

    @Schema(description = "采购总金额", example = "5000")
    private BigDecimal totalAmount;

    @Schema(description = "采购状态：1-待确认 2-已确认 3-生产中 4-已发货 5-已完成", example = "1")
    private Integer status;

    @Schema(description = "备注", example = "备注信息")
    private String remark;

    @Schema(description = "附件列表")
    private List<String> attachments;

    @Schema(description = "采购明细列表")
    private List<ErpPurchaseItemSaveReqVO> items;

    @Data
    public static class ErpPurchaseItemSaveReqVO {

        @Schema(description = "明细编号", example = "1")
        private Long id;

        @Schema(description = "产品编号", requiredMode = Schema.RequiredMode.REQUIRED, example = "1")
        @NotNull(message = "产品编号不能为空")
        private Long productId;

        @Schema(description = "产品名称", example = "智能门锁")
        private String productName;

        @Schema(description = "采购数量", requiredMode = Schema.RequiredMode.REQUIRED, example = "10")
        @NotNull(message = "采购数量不能为空")
        private Integer quantity;

        @Schema(description = "采购单价", example = "500")
        private BigDecimal unitPrice;

        @Schema(description = "小计金额", example = "5000")
        private BigDecimal totalPrice;

    }

}