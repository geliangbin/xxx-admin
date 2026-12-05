package com.nexloko.lkl.module.erp.controller.admin.returnexchange.vo;

import cn.idev.excel.annotation.ExcelIgnore;
import cn.idev.excel.annotation.ExcelProperty;
import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Schema(description = "管理后台 - ERP 退换货记录 Response VO")
@Data
public class ErpReturnExchangeRespVO {

    @ExcelProperty("退换货编号")
    @Schema(description = "退换货编号", requiredMode = Schema.RequiredMode.REQUIRED, example = "1")
    private Long id;

    @ExcelProperty("订单编号")
    @Schema(description = "订单编号", example = "1")
    private Long orderId;

    @ExcelProperty("订单号")
    @Schema(description = "订单号", example = "ORD202301010001")
    private String orderNo;

    @ExcelProperty("产品编号")
    @Schema(description = "产品编号", example = "1")
    private Long productId;

    @ExcelProperty("产品名称")
    @Schema(description = "产品名称", example = "智能门锁")
    private String productName;

    @ExcelProperty("退换货数量")
    @Schema(description = "退换货数量", example = "1")
    private Integer quantity;

    @ExcelProperty("退换货类型")
    @Schema(description = "退换货类型：1-退货 2-换货", example = "1")
    private Integer type;

    @ExcelProperty("申请日期")
    @Schema(description = "申请日期", example = "2023-01-01")
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate applyDate;

    @ExcelProperty("处理状态")
    @Schema(description = "处理状态：1-待处理 2-处理中 3-已完成", example = "1")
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