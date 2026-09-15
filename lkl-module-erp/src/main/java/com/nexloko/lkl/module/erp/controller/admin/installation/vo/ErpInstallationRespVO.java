package com.nexloko.lkl.module.erp.controller.admin.installation.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import javax.validation.constraints.NotNull;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Schema(description = "管理后台 - ERP 安装记录 Response VO")
@Data
public class ErpInstallationRespVO {

    @Schema(description = "安装编号", requiredMode = Schema.RequiredMode.REQUIRED, example = "1")
    private Long id;

    @Schema(description = "订单编号", example = "1")
    private Long orderId;

    @Schema(description = "订单号", example = "ORD202301010001")
    private String orderNo;

    @Schema(description = "安装师傅编号", example = "1")
    private Long installerId;

    @Schema(description = "安装师傅姓名", example = "张三")
    private String installerName;

    @Schema(description = "安装日期", example = "2023-01-01")
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate installationDate;

    @Schema(description = "安装状态：1-待安装 2-安装中 3-已完成", example = "1")
    private Integer status;

    @Schema(description = "安装备注", example = "备注信息")
    private String remark;

    @Schema(description = "附件列表")
    private List<String> attachments;

    @Schema(description = "创建时间", requiredMode = Schema.RequiredMode.REQUIRED)
    private LocalDateTime createTime;

}