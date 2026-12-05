package com.nexloko.lkl.module.erp.controller.admin.installation.vo;

import cn.idev.excel.annotation.ExcelIgnore;
import cn.idev.excel.annotation.ExcelProperty;
import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Schema(description = "管理后台 - ERP 安装记录 Response VO")
@Data
public class ErpInstallationRespVO {

    @ExcelProperty("安装编号")
    @Schema(description = "安装编号", requiredMode = Schema.RequiredMode.REQUIRED, example = "1")
    private Long id;

    @ExcelProperty("订单编号")
    @Schema(description = "订单编号", example = "1")
    private Long orderId;

    @ExcelProperty("订单号")
    @Schema(description = "订单号", example = "ORD202301010001")
    private String orderNo;

    @ExcelProperty("安装师傅编号")
    @Schema(description = "安装师傅编号", example = "1")
    private Long installerId;

    @ExcelProperty("安装师傅姓名")
    @Schema(description = "安装师傅姓名", example = "张三")
    private String installerName;

    @ExcelProperty("安装日期")
    @Schema(description = "安装日期", example = "2023-01-01")
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate installationDate;

    @ExcelProperty("安装状态")
    @Schema(description = "安装状态：1-待安装 2-安装中 3-已完成", example = "1")
    private Integer status;

    @ExcelProperty("安装备注")
    @Schema(description = "安装备注", example = "备注信息")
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