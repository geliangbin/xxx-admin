package com.nexloko.lkl.module.erp.controller.admin.returnexchange.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import javax.validation.constraints.NotNull;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Schema(description = "管理后台 - ERP 退换货记录 Response VO")
@Data
public class ErpReturnExchangeRespVO {

    @Schema(description = "退换货编号", requiredMode = Schema.RequiredMode.REQUIRED, example = "1")
    private Long id;

    @Schema(description = "订单编号", example = "1")
    private Long orderId;

    @Schema(description = "订单号", example = "ORD202301010001")
    private String orderNo;

    @Schema(description = "产品编号", example = "1")
    private Long productId;

    @Schema(description = "产品名称", example = "智能门锁")
    private String productName;

    @Schema(description = "退换货数量", example = "1")
    private Integer quantity;

    @Schema(description = "退换货类型：1-退货 2-换货", example = "1")
    private Integer type;

    @Schema(description = "申请日期", example = "2023-01-01")
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate applyDate;

    @Schema(description = "处理状态：1-待处理 2-处理中 3-已完成", example = "1")
    private Integer status;

    @Schema(description = "备注", example = "备注信息")
    private String remark;

    @Schema(description = "附件列表")
    private List<String> attachments;

    @Schema(description = "创建时间", requiredMode = Schema.RequiredMode.REQUIRED)
    private LocalDateTime createTime;

}