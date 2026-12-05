package com.nexloko.lkl.module.erp.controller.admin.installation.vo;

import com.nexloko.lkl.framework.common.pojo.PageParam;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDate;
import java.time.LocalDateTime;

import static com.nexloko.lkl.framework.common.util.date.DateUtils.FORMAT_YEAR_MONTH_DAY_HOUR_MINUTE_SECOND;

@Schema(description = "管理后台 - ERP 安装记录分页 Request VO")
@Data
@NoArgsConstructor
@EqualsAndHashCode(callSuper = true)
public class ErpInstallationPageReqVO extends PageParam {

    @Schema(description = "订单编号", example = "1")
    private Long orderId;

    @Schema(description = "订单号", example = "ORD20220701001")
    private String orderNo;

    @Schema(description = "安装师傅编号", example = "1")
    private Long installerId;

    @Schema(description = "安装师傅姓名", example = "张三")
    private String installerName;

    @Schema(description = "安装状态", example = "1")
    private Integer status;

    @Schema(description = "所属酒店编号", example = "1")
    private Long storeId;

    @Schema(description = "安装日期", example = "[2022-07-01, 2022-07-31]")
    @DateTimeFormat(pattern = "yyyy-MM-dd")
    private LocalDate[] installationDate;

    @Schema(description = "创建时间", example = "[2022-07-01 00:00:00, 2022-07-01 23:59:59]")
    @DateTimeFormat(pattern = FORMAT_YEAR_MONTH_DAY_HOUR_MINUTE_SECOND)
    private LocalDateTime[] createTime;

}