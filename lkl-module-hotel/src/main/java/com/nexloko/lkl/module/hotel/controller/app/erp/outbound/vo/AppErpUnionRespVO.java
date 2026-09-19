package com.nexloko.lkl.module.hotel.controller.app.erp.outbound.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 酒店端 - ERP 出库/签收/验收 统一列表 Response VO
 *
 * <p>一个列表接口聚合三类业务数据，用 {@code type} 区分：outbound-出库单 / sign-签收 / acceptance-验收。</p>
 *
 * @author lkl
 */
@Schema(description = "酒店端 - ERP 出库/签收/验收 统一列表 Response VO（type 区分业务类型）")
@Data
public class AppErpUnionRespVO {

    @Schema(description = "业务类型：outbound-出库单 sign-签收 acceptance-验收", requiredMode = Schema.RequiredMode.REQUIRED, example = "outbound")
    private String type;

    @Schema(description = "记录编号", requiredMode = Schema.RequiredMode.REQUIRED, example = "1")
    private Long id;

    @Schema(description = "单号（出库单号 / 发货单号 / 订单号）", example = "OB202301010001")
    private String no;

    @Schema(description = "关联订单编号", example = "1")
    private Long orderId;

    @Schema(description = "订单号", example = "ORD202301010001")
    private String orderNo;

    @Schema(description = "所属酒店编号（h_store.id）", example = "1")
    private Long storeId;

    @Schema(description = "所属酒店名称", example = "XX酒店")
    private String storeName;

    @Schema(description = "状态（各业务含义不同：出库 1待出库/2已出库/3已取消；签收 1正常/2异常；验收 1已通过）", example = "1")
    private Integer status;

    @Schema(description = "业务日期（出库日期 / 签收日期 / 验收日期）", example = "2023-01-01")
    private LocalDate bizDate;

    @Schema(description = "备注", example = "备注信息")
    private String remark;

    @Schema(description = "附件列表（JSON数组，完整可访问URL）")
    private List<String> attachments;

    @Schema(description = "创建时间", requiredMode = Schema.RequiredMode.REQUIRED)
    private LocalDateTime createTime;

}
