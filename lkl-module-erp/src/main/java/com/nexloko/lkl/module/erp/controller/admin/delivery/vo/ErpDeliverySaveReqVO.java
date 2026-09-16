package com.nexloko.lkl.module.erp.controller.admin.delivery.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import javax.validation.constraints.NotNull;
import java.time.LocalDate;
import java.util.List;

@Schema(description = "管理后台 - ERP 发货单创建/修改 Request VO")
@Data
public class ErpDeliverySaveReqVO {

    @Schema(description = "发货单编号", example = "1")
    private Long id;

    @Schema(description = "出库单编号", example = "1")
    private Long outboundId;

    @Schema(description = "出库单号", example = "OB202301010001")
    private String outboundNo;

    @Schema(description = "订单编号", example = "1")
    private Long orderId;

    @Schema(description = "订单号", example = "ORD202301010001")
    private String orderNo;

    @Schema(description = "物流公司", example = "顺丰")
    private String logisticsCompany;

    @Schema(description = "物流单号", example = "SF1234567890")
    private String logisticsNo;

    @Schema(description = "发货日期", example = "2023-01-01")
    private LocalDate deliveryDate;

    @Schema(description = "发货状态：1-待发货 2-已发货 3-已签收", example = "1")
    private Integer status;

    @Schema(description = "备注", example = "备注信息")
    private String remark;

    @Schema(description = "附件列表")
    private List<String> attachments;

}