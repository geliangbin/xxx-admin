package com.nexloko.lkl.module.hotel.controller.admin.beancomm.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;

@Schema(description = "管理后台 - 门锁透传开门/关门 Request VO")
@Data
public class BeancommDoorLockPassthroughReqVO {

    @Schema(description = "我方门店ID", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotNull(message = "门店ID不能为空")
    private Long storeId;

    @Schema(description = "我方房间ID", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotNull(message = "房间ID不能为空")
    private Long roomId;

    @Schema(description = "入住单ID，可选，用于日志/业务关联")
    private Long orderId;

    @Schema(description = "h_room_device_bind.id。必须传入需要透传的翼数设备绑定ID，避免同房多设备误控", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotNull(message = "设备绑定ID不能为空")
    private Long bindId;

    @Schema(description = "门锁动作：open=开门，close=关门", requiredMode = Schema.RequiredMode.REQUIRED, example = "open")
    @NotBlank(message = "门锁动作不能为空")
    private String command;

    @Schema(description = "可选：本次直接下发的透传 HEX。为空时使用后端配置 hotel.beancomm.open.door-lock-open-payload / door-lock-close-payload")
    private String data;
}
