package com.nexloko.lkl.module.hotel.controller.app.alert.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import javax.validation.constraints.NotNull;

@Schema(description = "B端 - 告警事件汇总 Request VO")
@Data
public class AppAlertEventSummaryReqVO {
    @NotNull(message = "门店ID不能为空")
    private Long storeId;
}