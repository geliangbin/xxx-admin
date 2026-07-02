package com.nexloko.lkl.module.hotel.controller.admin.beancomm.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import javax.validation.constraints.NotNull;

@Schema(description = "管理后台 - 插卡取电/干接点透传开门 Request VO")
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

    @Schema(description = "h_room_device_bind.id。必须传入插卡取电/干接点设备绑定ID", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotNull(message = "设备绑定ID不能为空")
    private Long bindId;

    @Schema(description = "开门动作：normal=普通开门(0x0D)，emergency=应急开门(0x0E)；为空或旧 open 时兼容为 normal", example = "normal")
    private String command;
}
