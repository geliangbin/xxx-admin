package com.nexloko.lkl.module.erp.controller.admin.sign.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import javax.validation.constraints.NotNull;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Schema(description = "管理后台 - ERP 签收记录 Response VO")
@Data
public class ErpSignRespVO {

    @Schema(description = "签收编号", requiredMode = Schema.RequiredMode.REQUIRED, example = "1")
    private Long id;

    @Schema(description = "发货单编号", example = "1")
    private Long deliveryId;

    @Schema(description = "发货单号", example = "DL202301010001")
    private String deliveryNo;

    @Schema(description = "签收日期", example = "2023-01-01")
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate signDate;

    @Schema(description = "签收人", example = "张三")
    private String signPerson;

    @Schema(description = "签收状态：1-待签收 2-已签收 3-部分签收", example = "1")
    private Integer status;

    @Schema(description = "备注", example = "备注信息")
    private String remark;

    @Schema(description = "附件列表")
    private List<String> attachments;

    @Schema(description = "创建时间", requiredMode = Schema.RequiredMode.REQUIRED)
    private LocalDateTime createTime;

}