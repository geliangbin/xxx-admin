package com.nexloko.lkl.module.erp.controller.admin.outbound.vo;

import cn.idev.excel.annotation.ExcelIgnore;
import cn.idev.excel.annotation.ExcelProperty;
import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Schema(description = "管理后台 - ERP 出库单 Response VO")
@Data
public class ErpOutboundRespVO {

    @ExcelProperty("出库单编号")
    @Schema(description = "出库单编号", requiredMode = Schema.RequiredMode.REQUIRED, example = "1")
    private Long id;

    @ExcelProperty("出库单号")
    @Schema(description = "出库单号", requiredMode = Schema.RequiredMode.REQUIRED, example = "OB202301010001")
    private String outboundNo;

    @ExcelProperty("采购单编号")
    @Schema(description = "采购单编号", example = "1")
    private Long purchaseId;

    @ExcelProperty("采购单号")
    @Schema(description = "采购单号", example = "PO202301010001")
    private String purchaseNo;

    @ExcelProperty("订单编号")
    @Schema(description = "订单编号", example = "1")
    private Long orderId;

    @ExcelProperty("订单号")
    @Schema(description = "订单号", example = "ORD202301010001")
    private String orderNo;

    @ExcelProperty("所属酒店")
    @Schema(description = "所属酒店编号（h_store.id）", example = "1")
    private Long storeId;

    @ExcelProperty("所属酒店名称")
    @Schema(description = "所属酒店名称", example = "XX酒店")
    private String storeName;

    @ExcelProperty("出库日期")
    @Schema(description = "出库日期", example = "2023-01-01")
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate outboundDate;

    @ExcelProperty("出库状态")
    @Schema(description = "出库状态：1-待出库 2-已出库 3-已取消", example = "1")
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