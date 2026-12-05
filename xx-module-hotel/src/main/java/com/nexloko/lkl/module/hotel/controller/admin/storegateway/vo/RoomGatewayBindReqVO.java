package com.nexloko.lkl.module.hotel.controller.admin.storegateway.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import javax.validation.constraints.NotNull;

@Data
@Schema(description = "后台 - 固定房间绑定网关（仅平台归属，不下发MQTT）")
public class RoomGatewayBindReqVO {
    @NotNull(message = "门店ID不能为空")
    private Long storeId;
    @NotNull(message = "房间ID不能为空")
    private Long roomId;
    @NotNull(message = "网关设备ID不能为空")
    private Long deviceId;
}
