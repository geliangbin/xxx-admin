package com.nexloko.lkl.module.erp.controller.admin.purchase.vo;

import com.nexloko.lkl.framework.common.pojo.PageParam;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDate;
import java.time.LocalDateTime;

import static com.nexloko.lkl.framework.common.util.date.DateUtils.FORMAT_YEAR_MONTH_DAY_HOUR_MINUTE_SECOND;

@Schema(description = "管理后台 - ERP 采购单分页 Request VO")
@Data
@NoArgsConstructor
@EqualsAndHashCode(callSuper = true)
public class ErpPurchasePageReqVO extends PageParam {

    @Schema(description = "采购单号", example = "PO202301010001")
    private String purchaseNo;

    @Schema(description = "订单号", example = "ORD202301010001")
    private String orderNo;

    @Schema(description = "工厂名称", example = "XX床垫厂")
    private String factoryName;

    @Schema(description = "订单编号", example = "1")
    private Long orderId;

    @Schema(description = "所属酒店编号", example = "1")
    private Long storeId;

    @Schema(description = "工厂编号", example = "1")
    private Long factoryId;

    @Schema(description = "采购状态", example = "1")
    private Integer status;

    @Schema(description = "采购日期", example = "[2022-07-01, 2022-07-31]")
    @DateTimeFormat(pattern = "yyyy-MM-dd")
    private LocalDate[] purchaseDate;

    @Schema(description = "创建时间", example = "[2022-07-01 00:00:00, 2022-07-01 23:59:59]")
    @DateTimeFormat(pattern = FORMAT_YEAR_MONTH_DAY_HOUR_MINUTE_SECOND)
    private LocalDateTime[] createTime;


    /**
     * 付款状态
     *
     * 1-未付款 2-已付预付 3-已付全款 4-已收齐
     */
    private Integer paymentStatus;

}