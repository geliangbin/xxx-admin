package com.nexloko.lkl.module.erp.controller.admin.finance.account.vo;

import com.nexloko.lkl.framework.common.pojo.PageParam;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDateTime;

import static com.nexloko.lkl.framework.common.util.date.DateUtils.FORMAT_YEAR_MONTH_DAY_HOUR_MINUTE_SECOND;

@Schema(description = "管理后台 - ERP 账户分页 Request VO")
@Data
@NoArgsConstructor
@EqualsAndHashCode(callSuper = true)
public class ErpFinanceAccountPageReqVO extends PageParam {

    @Schema(description = "账户名称", example = "工商银行")
    private String name;

    @Schema(description = "所属酒店编号", example = "1")
    private Long storeId;

    @Schema(description = "账户编号", example = "ICBC001")
    private String no;

    @Schema(description = "开启状态", example = "0")
    private Integer status;

    @Schema(description = "创建时间", example = "[2022-07-01 00:00:00, 2022-07-01 23:59:59]")
    @DateTimeFormat(pattern = FORMAT_YEAR_MONTH_DAY_HOUR_MINUTE_SECOND)
    private LocalDateTime[] createTime;

}
