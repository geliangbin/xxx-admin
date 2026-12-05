package com.nexloko.lkl.module.erp.controller.admin.purchase.vo;

import cn.idev.excel.annotation.ExcelIgnore;
import cn.idev.excel.annotation.ExcelProperty;
import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Schema(description = "管理后台 - ERP 采购单 Response VO")
@Data
public class ErpPurchaseRespVO {

    @ExcelProperty("采购单编号")
    @Schema(description = "采购单编号", requiredMode = Schema.RequiredMode.REQUIRED, example = "1")
    private Long id;

    @ExcelProperty("采购单号")
    @Schema(description = "采购单号", requiredMode = Schema.RequiredMode.REQUIRED, example = "PO202301010001")
    private String purchaseNo;

    @ExcelProperty("订单编号")
    @Schema(description = "订单编号", example = "1")
    private Long orderId;

    @ExcelProperty("订单号")
    @Schema(description = "订单号", example = "ORD202301010001")
    private String orderNo;

    @ExcelProperty("工厂编号")
    @Schema(description = "工厂编号", example = "1")
    private Long factoryId;

    @ExcelProperty("工厂名称")
    @Schema(description = "工厂名称", example = "XX工厂")
    private String factoryName;

    @ExcelProperty("采购日期")
    @Schema(description = "采购日期", example = "2023-01-01")
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate purchaseDate;

    @ExcelProperty("预计交货日期")
    @Schema(description = "预计交货日期", example = "2023-01-10")
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate expectedDeliveryDate;

    @ExcelProperty("采购总金额")
    @Schema(description = "采购总金额", example = "5000")
    private BigDecimal totalAmount;

    @ExcelProperty("采购状态")
    @Schema(description = "采购状态：1-待确认 2-已确认 3-生产中 4-已发货 5-已完成", example = "1")
    private Integer status;

    @ExcelProperty("备注")
    @Schema(description = "备注", example = "备注信息")
    private String remark;

    @ExcelIgnore
    @Schema(description = "附件列表")
    private List<String> attachments;

    @ExcelProperty("附件图片")
    @Schema(description = "附件图片（导出专用）")
    private String attachmentImages;

    @ExcelProperty("附件文件")
    @Schema(description = "附件文件（导出专用）")
    private String attachmentFiles;

    @ExcelProperty("创建时间")
    @Schema(description = "创建时间", requiredMode = Schema.RequiredMode.REQUIRED)
    private LocalDateTime createTime;

}