package com.nexloko.lkl.module.erp.controller.admin.order.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

@Schema(description = "管理后台 - ERP 订单创建/修改 Request VO")
@Data
public class ErpOrderSaveReqVO {

    @Schema(description = "订单编号", example = "1")
    private Long id;

    @Schema(description = "客户编号", requiredMode = Schema.RequiredMode.REQUIRED, example = "1")
    @NotNull(message = "客户编号不能为空")
    private Long customerId;

    @Schema(description = "客户名称", example = "XX客户")
    private String customerName;

    @Schema(description = "所属门店编号", example = "1")
    private Long storeId;

    @Schema(description = "所属门店名称", example = "XX酒店")
    private String storeName;

    @Schema(description = "订单日期", example = "2023-01-01")
    private LocalDate orderDate;

    @Schema(description = "预计安装日期", example = "2023-01-10")
    private LocalDate expectedInstallDate;

    @Schema(description = "订单金额", example = "10000")
    private BigDecimal totalAmount;

    @Schema(description = "付款方式：1-全款 2-预付+尾款", example = "1")
    private Integer paymentType;

    @Schema(description = "预付金额", example = "3000")
    private BigDecimal prepaidAmount;

    @Schema(description = "尾款金额", example = "7000")
    private BigDecimal finalAmount;

    @Schema(description = "已付金额", example = "3000")
    private BigDecimal paidAmount;

    @Schema(description = "付款状态：1-未付款 2-已付预付 3-已付全款 4-已收齐", example = "1")
    private Integer paymentStatus;

    @Schema(description = "订单状态：0-已取消 1-待确认 2-已确认 3-待出库 4-待发货 5-待签收 6-待安装 7-安装中 8-已安装 9-待验收 10-已完成（新建只允许 1/2）", example = "1")
    private Integer status;

    @Schema(description = "备注", example = "备注信息")
    private String remark;

    @Schema(description = "附件列表")
    private List<String> attachments;

    @Schema(description = "订单明细列表")
    private List<ErpOrderItemSaveReqVO> items;

    @Data
    public static class ErpOrderItemSaveReqVO {

        @Schema(description = "明细编号", example = "1")
        private Long id;

        @Schema(description = "产品编号", requiredMode = Schema.RequiredMode.REQUIRED, example = "1")
        @NotNull(message = "产品编号不能为空")
        private Long productId;

        @Schema(description = "产品名称", example = "智能门锁")
        private String productName;

        @Schema(description = "产品数量", requiredMode = Schema.RequiredMode.REQUIRED, example = "10")
        @NotNull(message = "产品数量不能为空")
        private Integer quantity;

        @Schema(description = "产品单价", example = "500")
        private BigDecimal unitPrice;

        @Schema(description = "小计金额", example = "5000")
        private BigDecimal totalPrice;

    }

}