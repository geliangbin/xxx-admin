package com.nexloko.lkl.module.hotel.controller.admin.beancomm.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import javax.validation.constraints.NotNull;

@Schema(description = "管理后台 - 插卡取电透传 Request VO")
@Data
public class BeancommDevicePassthroughReqVO {

    @Schema(description = "我方门店ID", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotNull(message = "门店ID不能为空")
    private Long storeId;

    @Schema(description = "我方房间ID", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotNull(message = "房间ID不能为空")
    private Long roomId;

    @Schema(description = "入住单ID，可选，仅用于控制台日志关联")
    private Long orderId;

    @Schema(description = "h_room_device_bind.id。现阶段只允许传插卡取电设备绑定ID", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotNull(message = "设备绑定ID不能为空")
    private Long bindId;

    @Schema(description = "透传动作：open=透传开门，close=透传关门；为空时兼容旧逻辑默认 open", example = "open")
    private String command;
}
