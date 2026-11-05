package com.nexloko.lkl.module.hotel.controller.admin.alert.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import javax.validation.constraints.Max;
import javax.validation.constraints.Min;
import javax.validation.constraints.NotNull;

/**
 * 预警规则列表内联修改重复提醒间隔的请求参数。
 */
@Data
@Schema(description = "管理后台 - 预警规则重复提醒间隔内联更新 Request VO")
public class AlertRuleSilenceUpdateReqVO {

    @NotNull(message = "规则ID不能为空")
    @Schema(description = "规则ID", requiredMode = Schema.RequiredMode.REQUIRED)
    private Long id;

    @NotNull(message = "当前酒店不能为空")
    @Schema(description = "当前酒店ID", requiredMode = Schema.RequiredMode.REQUIRED)
    private Long storeId;

    @NotNull(message = "重复提醒间隔不能为空")
    @Min(value = 1, message = "重复提醒间隔必须大于等于1分钟")
    @Max(value = 1440, message = "重复提醒间隔不能超过1440分钟")
    @Schema(description = "重复提醒间隔，单位分钟，范围1-1440", requiredMode = Schema.RequiredMode.REQUIRED)
    private Integer silenceMinutes;
}
