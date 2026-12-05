package com.nexloko.lkl.module.erp.controller.admin.finance.receipt.vo;

import cn.idev.excel.annotation.ExcelIgnore;
import cn.idev.excel.annotation.ExcelProperty;
import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Schema(description = "管理后台 - ERP 收款单 Response VO")
@Data
public class ErpFinanceReceiptRespVO {

    @ExcelProperty("收款单编号")
    @Schema(description = "收款单编号", requiredMode = Schema.RequiredMode.REQUIRED, example = "1")
    private Long id;

    @ExcelProperty("收款单号")
    @Schema(description = "收款单号", requiredMode = Schema.RequiredMode.REQUIRED, example = "RK202301010001")
    private String no;

    @ExcelProperty("销售订单编号")
    @Schema(description = "销售订单编号", example = "1")
    private Long orderId;

    @ExcelProperty("销售订单号")
    @Schema(description = "销售订单号", example = "ORD202301010001")
    private String orderNo;

    @ExcelProperty("收款账户编号")
    @Schema(description = "收款账户编号", example = "1")
    private Long accountId;

    @ExcelProperty("账户名称")
    @Schema(description = "账户名称", example = "工商银行")
    private String accountName;

    @ExcelProperty("收款日期")
    @Schema(description = "收款日期", requiredMode = Schema.RequiredMode.REQUIRED, example = "2023-01-01")
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate receiptDate;

    @ExcelProperty("收款金额")
    @Schema(description = "收款金额", requiredMode = Schema.RequiredMode.REQUIRED, example = "100")
    private BigDecimal price;

    @ExcelProperty("备注")
    @Schema(description = "备注", example = "备注信息")
    private String remark;

    @ExcelProperty("状态")
    @Schema(description = "状态", requiredMode = Schema.RequiredMode.REQUIRED, example = "0")
    private Integer status;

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