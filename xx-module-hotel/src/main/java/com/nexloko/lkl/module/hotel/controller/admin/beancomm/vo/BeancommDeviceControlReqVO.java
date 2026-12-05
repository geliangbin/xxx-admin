package com.nexloko.lkl.module.hotel.controller.admin.beancomm.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;
import java.util.Map;

@Schema(description = "管理后台 - 翼数通用设备控制 Request VO")
@Data
public class BeancommDeviceControlReqVO {

    @Schema(description = "我方门店ID", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotNull(message = "门店ID不能为空")
    private Long storeId;

    @Schema(description = "我方房间ID", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotNull(message = "房间ID不能为空")
    private Long roomId;

    @Schema(description = "入住单ID，可选，用于权限/日志关联")
    private Long orderId;

    @Schema(description = "h_room_device_bind.id，推荐必传，避免同房多设备控制错设备")
    @NotNull(message = "设备绑定ID不能为空")
    private Long bindId;

    @Schema(description = "翼数动作，例如 turn_on / turn_off / open_curtain / set_brightness / set_ac_temperature", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotBlank(message = "控制动作不能为空")
    private String action;

    @Schema(description = "翼数 payload，按设备动作传 index / brightness / position / temperature / mode / speed 等")
    private Map<String, Object> payload;
}
