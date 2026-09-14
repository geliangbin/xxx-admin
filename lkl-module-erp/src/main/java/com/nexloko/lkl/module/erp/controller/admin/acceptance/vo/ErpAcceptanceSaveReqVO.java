package com.nexloko.lkl.module.erp.controller.admin.acceptance.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import javax.validation.constraints.NotNull;
import java.time.LocalDate;

@Schema(description = "管理后台 - ERP 验收记录创建/修改 Request VO")
@Data
public class ErpAcceptanceSaveReqVO {

    @Schema(description = "验收编号", example = "1")
    private Long id;

    @Schema(description = "订单编号", example = "1")
    private Long orderId;

    @Schema(description = "订单号", example = "ORD202301010001")
    private String orderNo;

    @Schema(description = "验收日期", example = "2023-01-01")
    private LocalDate acceptanceDate;

    @Schema(description = "验收人", example = "张三")
    private String acceptancePerson;

    @Schema(description = "验收状态：1-待验收 2-验收通过 3-验收不通过", example = "1")
    private Integer status;

    @Schema(description = "验收结果", example = "验收通过")
    private String result;

    @Schema(description = "备注", example = "备注信息")
    private String remark;

    @Schema(description = "附件列表")
    private String attachments;

}