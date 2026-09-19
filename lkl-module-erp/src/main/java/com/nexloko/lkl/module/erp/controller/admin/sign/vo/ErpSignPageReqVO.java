package com.nexloko.lkl.module.erp.controller.admin.sign.vo;

import com.nexloko.lkl.framework.common.pojo.PageParam;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDate;
import java.time.LocalDateTime;

import static com.nexloko.lkl.framework.common.util.date.DateUtils.FORMAT_YEAR_MONTH_DAY_HOUR_MINUTE_SECOND;

@Schema(description = "管理后台 - ERP 签收记录分页 Request VO")
@Data
@NoArgsConstructor
@EqualsAndHashCode(callSuper = true)
public class ErpSignPageReqVO extends PageParam {

    @Schema(description = "发货单编号", example = "1")
    private Long deliveryId;

    @Schema(description = "订单号", example = "ORD202301010001")
    private String orderNo;

    @Schema(description = "签收状态", example = "1")
    private Integer status;

    @Schema(description = "所属酒店编号", example = "1")
    private Long storeId;

    @Schema(description = "签收日期", example = "[2022-07-01, 2022-07-31]")
    @DateTimeFormat(pattern = "yyyy-MM-dd")
    private LocalDate[] signDate;

    @Schema(description = "创建时间", example = "[2022-07-01 00:00:00, 2022-07-01 23:59:59]")
    @DateTimeFormat(pattern = FORMAT_YEAR_MONTH_DAY_HOUR_MINUTE_SECOND)
    private LocalDateTime[] createTime;

}