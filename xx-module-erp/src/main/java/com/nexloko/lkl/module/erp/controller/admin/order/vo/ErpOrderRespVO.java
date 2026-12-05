package com.nexloko.lkl.module.erp.controller.admin.order.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import cn.idev.excel.annotation.ExcelIgnore;
import cn.idev.excel.annotation.ExcelProperty;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Schema(description = "管理后台 - ERP 订单 Response VO")
@Data
public class ErpOrderRespVO {

    @ExcelProperty("订单编号")
    @Schema(description = "订单编号", requiredMode = Schema.RequiredMode.REQUIRED, example = "1")
    private Long id;

    @ExcelProperty("订单号")
    @Schema(description = "订单号", requiredMode = Schema.RequiredMode.REQUIRED, example = "ORD202301010001")
    private String orderNo;

    @ExcelProperty("所属酒店")
    @Schema(description = "所属酒店编号（h_store.id）", example = "1")
    private Long storeId;

    @ExcelProperty("所属门店名称")
    @Schema(description = "所属门店名称", example = "XX酒店")
    private String storeName;

    @ExcelProperty("订单日期")
    @Schema(description = "订单日期", example = "2023-01-01")
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate orderDate;

    @ExcelProperty("预计安装日期")
    @Schema(description = "预计安装日期", example = "2023-01-10")
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate expectedInstallDate;

    @ExcelProperty("订单金额")
    @Schema(description = "订单金额", example = "10000")
    private BigDecimal totalAmount;

    @ExcelProperty("付款方式")
    @Schema(description = "付款方式：1-全款 2-预付+尾款", example = "1")
    private Integer paymentType;

    @ExcelProperty("预付金额")
    @Schema(description = "预付金额", example = "3000")
    private BigDecimal prepaidAmount;

    @ExcelProperty("尾款金额")
    @Schema(description = "尾款金额", example = "7000")
    private BigDecimal finalAmount;

    @ExcelProperty("已付金额")
    @Schema(description = "已付金额", example = "3000")
    private BigDecimal paidAmount;

    @ExcelProperty("付款状态")
    @Schema(description = "付款状态：1-未付款 2-已付预付 3-已付全款 4-已收齐", example = "1")
    private Integer paymentStatus;

    @ExcelProperty("订单状态")
    @Schema(description = "订单状态：0-已取消 1-待确认 2-已确认 3-待出库 4-待发货 5-待签收 6-待安装 7-安装中 8-已安装 9-待验收 10-已完成", example = "1")
    private Integer status;

    @ExcelProperty("备注")
    @Schema(description = "备注", example = "备注信息")
    private String remark;

    @ExcelIgnore
    @Schema(description = "附件列表")
    private List<String> attachments;

    @ExcelProperty("附件图片")
    @Schema(description = "附件图片（导出专用，多个用换行分隔）")
    private String attachmentImages;

    @ExcelProperty("附件文件")
    @Schema(description = "附件文件（导出专用，多个用换行分隔）")
    private String attachmentFiles;

    @ExcelProperty("创建时间")
    @Schema(description = "创建时间", requiredMode = Schema.RequiredMode.REQUIRED)
    private LocalDateTime createTime;

}