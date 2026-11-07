package com.nexloko.lkl.module.erp.controller.admin.expense.vo;

import cn.idev.excel.annotation.ExcelIgnore;
import cn.idev.excel.annotation.ExcelProperty;
import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Schema(description = "管理后台 - ERP 费用记录 Response VO")
@Data
public class ErpExpenseRespVO {

    @ExcelProperty("费用编号")
    @Schema(description = "费用编号", requiredMode = Schema.RequiredMode.REQUIRED, example = "1")
    private Long id;

    @ExcelProperty("订单编号")
    @Schema(description = "订单编号", example = "1")
    private Long orderId;

    @ExcelProperty("订单号")
    @Schema(description = "订单号", example = "ORD202301010001")
    private String orderNo;

    @ExcelProperty("费用类型")
    @Schema(description = "费用类型：1-安装费 2-运输费 3-其他", example = "1")
    private Integer expenseType;

    @ExcelProperty("费用金额")
    @Schema(description = "费用金额", example = "100")
    private BigDecimal amount;

    @ExcelProperty("费用日期")
    @Schema(description = "费用日期", example = "2023-01-01")
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate expenseDate;

    @ExcelProperty("费用说明")
    @Schema(description = "费用说明", example = "安装师傅费用")
    private String description;

    @ExcelProperty("备注")
    @Schema(description = "备注", example = "备注信息")
    private String remark;

    @ExcelProperty("关联订单状态")
    @Schema(description = "关联订单状态（1-待确认 2-已确认 3-已完成 4-已取消）", example = "1")
    private Integer orderStatus;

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