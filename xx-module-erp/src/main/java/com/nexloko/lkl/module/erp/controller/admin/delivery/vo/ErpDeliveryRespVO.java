package com.nexloko.lkl.module.erp.controller.admin.delivery.vo;

import cn.idev.excel.annotation.ExcelIgnore;
import cn.idev.excel.annotation.ExcelProperty;
import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Schema(description = "管理后台 - ERP 发货单 Response VO")
@Data
public class ErpDeliveryRespVO {

    @ExcelProperty("发货单编号")
    @Schema(description = "发货单编号", requiredMode = Schema.RequiredMode.REQUIRED, example = "1")
    private Long id;

    @ExcelProperty("发货单号")
    @Schema(description = "发货单号", requiredMode = Schema.RequiredMode.REQUIRED, example = "DL202301010001")
    private String deliveryNo;

    @ExcelProperty("出库单编号")
    @Schema(description = "出库单编号", example = "1")
    private Long outboundId;

    @ExcelProperty("出库单号")
    @Schema(description = "出库单号", example = "OB202301010001")
    private String outboundNo;

    @ExcelProperty("订单编号")
    @Schema(description = "订单编号", example = "1")
    private Long orderId;

    @ExcelProperty("订单号")
    @Schema(description = "订单号", example = "ORD202301010001")
    private String orderNo;

    @ExcelProperty("物流公司")
    @Schema(description = "物流公司", example = "顺丰")
    private String logisticsCompany;

    @ExcelProperty("物流单号")
    @Schema(description = "物流单号", example = "SF1234567890")
    private String logisticsNo;

    @ExcelProperty("发货日期")
    @Schema(description = "发货日期", example = "2023-01-01")
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate deliveryDate;

    @ExcelProperty("发货状态")
    @Schema(description = "发货状态：1-待发货 2-已发货 3-已签收", example = "1")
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