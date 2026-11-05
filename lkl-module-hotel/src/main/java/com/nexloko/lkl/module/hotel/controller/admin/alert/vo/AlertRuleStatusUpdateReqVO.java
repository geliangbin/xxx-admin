package com.nexloko.lkl.module.hotel.controller.admin.alert.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import javax.validation.constraints.Max;
import javax.validation.constraints.Min;
import javax.validation.constraints.NotNull;

/**
 * 预警规则列表内联切换启用状态的请求参数。
 */
@Data
@Schema(description = "管理后台 - 预警规则状态内联更新 Request VO")
public class AlertRuleStatusUpdateReqVO {

    @NotNull(message = "规则ID不能为空")
    @Schema(description = "规则ID", requiredMode = Schema.RequiredMode.REQUIRED)
    private Long id;

    @NotNull(message = "当前酒店不能为空")
    @Schema(description = "当前酒店ID", requiredMode = Schema.RequiredMode.REQUIRED)
    private Long storeId;

    @NotNull(message = "启用状态不能为空")
    @Min(value = 0, message = "启用状态只能为0或1")
    @Max(value = 1, message = "启用状态只能为0或1")
    @Schema(description = "启用状态：0禁用，1启用", requiredMode = Schema.RequiredMode.REQUIRED)
    private Integer enableStatus;
}
