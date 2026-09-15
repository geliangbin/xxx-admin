package com.nexloko.lkl.module.erp.controller.admin.sign.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import javax.validation.constraints.NotNull;
import java.time.LocalDate;
import java.util.List;

@Schema(description = "管理后台 - ERP 签收记录创建/修改 Request VO")
@Data
public class ErpSignSaveReqVO {

    @Schema(description = "签收编号", example = "1")
    private Long id;

    @Schema(description = "发货单编号", example = "1")
    private Long deliveryId;

    @Schema(description = "发货单号", example = "DL202301010001")
    private String deliveryNo;

    @Schema(description = "订单编号", example = "1")
    private Long orderId;

    @Schema(description = "订单号", example = "ORD202301010001")
    private String orderNo;

    @Schema(description = "签收日期", example = "2023-01-01")
    private LocalDate signDate;

    @Schema(description = "签收人", example = "张三")
    private String signPerson;

    @Schema(description = "签收状态：1-待签收 2-已签收 3-部分签收", example = "1")
    private Integer status;

    @Schema(description = "备注", example = "备注信息")
    private String remark;

    @Schema(description = "附件列表")
    private List<String> attachments;

}