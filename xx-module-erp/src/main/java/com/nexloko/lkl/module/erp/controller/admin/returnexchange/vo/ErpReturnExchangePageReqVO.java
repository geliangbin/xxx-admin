package com.nexloko.lkl.module.erp.controller.admin.returnexchange.vo;

import com.nexloko.lkl.framework.common.pojo.PageParam;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDate;
import java.time.LocalDateTime;

import static com.nexloko.lkl.framework.common.util.date.DateUtils.FORMAT_YEAR_MONTH_DAY_HOUR_MINUTE_SECOND;

@Schema(description = "管理后台 - ERP 退换货记录分页 Request VO")
@Data
@NoArgsConstructor
@EqualsAndHashCode(callSuper = true)
public class ErpReturnExchangePageReqVO extends PageParam {

    @Schema(description = "订单编号", example = "1")
    private Long orderId;

    @Schema(description = "所属酒店编号", example = "1")
    private Long storeId;

    @Schema(description = "产品编号", example = "1")
    private Long productId;

    @Schema(description = "退换货类型：1-退货 2-换货", example = "1")
    private Integer type;

    @Schema(description = "处理状态：1-待处理 2-处理中 3-已完成", example = "1")
    private Integer status;

    @Schema(description = "申请日期", example = "[2022-07-01, 2022-07-31]")
    @DateTimeFormat(pattern = "yyyy-MM-dd")
    private LocalDate[] applyDate;

    @Schema(description = "创建时间", example = "[2022-07-01 00:00:00, 2022-07-01 23:59:59]")
    @DateTimeFormat(pattern = FORMAT_YEAR_MONTH_DAY_HOUR_MINUTE_SECOND)
    private LocalDateTime[] createTime;

}