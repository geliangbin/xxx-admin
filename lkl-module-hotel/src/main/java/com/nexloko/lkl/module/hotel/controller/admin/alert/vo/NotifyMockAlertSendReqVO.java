package com.nexloko.lkl.module.hotel.controller.admin.alert.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;

@Schema(description = "管理后台 - Postman 模拟飞房/门锁告警发送 Request VO")
@Data
public class NotifyMockAlertSendReqVO {

    @Schema(description = "门店ID", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotNull(message = "门店ID不能为空")
    private Long storeId;

    @Schema(description = "房间号")
    private String roomNo;

    @Schema(description = "设备MAC")
    private String deviceMac;

    @Schema(description = "事件类型编码", example = "NON_ORDER_UNLOCK")
    private String eventType;

    @Schema(description = "事件标题", example = "非订单期开锁")
    private String eventTitle;

    @Schema(description = "事件内容")
    private String eventContent;

    @Schema(description = "事件发生时间，格式：yyyy-MM-dd HH:mm:ss；不传则取当前时间")
    private String eventTime;

    @Schema(description = "微信模板ID；不传时使用 h_alert_rule 中事件类型对应模板ID")
    private String templateId;

    @Schema(description = "模板点击跳转 URL；不传时使用 h_alert_rule.detail_url")
    private String detailUrl;
}
