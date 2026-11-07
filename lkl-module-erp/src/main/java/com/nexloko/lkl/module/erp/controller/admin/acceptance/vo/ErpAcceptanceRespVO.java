package com.nexloko.lkl.module.erp.controller.admin.acceptance.vo;

import cn.idev.excel.annotation.ExcelIgnore;
import cn.idev.excel.annotation.ExcelProperty;
import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Schema(description = "管理后台 - ERP 验收记录 Response VO")
@Data
public class ErpAcceptanceRespVO {

    @ExcelProperty("验收编号")
    @Schema(description = "验收编号", requiredMode = Schema.RequiredMode.REQUIRED, example = "1")
    private Long id;

    @ExcelProperty("订单编号")
    @Schema(description = "订单编号", example = "1")
    private Long orderId;

    @ExcelProperty("订单号")
    @Schema(description = "订单号", example = "ORD202301010001")
    private String orderNo;

    @ExcelProperty("验收日期")
    @Schema(description = "验收日期", example = "2023-01-01")
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate acceptanceDate;

    @ExcelProperty("验收人")
    @Schema(description = "验收人", example = "张三")
    private String acceptancePerson;

    @ExcelProperty("验收状态")
    @Schema(description = "验收状态：1-待验收 2-验收通过 3-验收不通过", example = "1")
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