package com.nexloko.lkl.module.hotel.controller.admin.roomdevicebind.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;

/** 仅平台关系解绑；前端二次确认，原因与审计内容由服务端生成。 */
@Data
@Schema(description = "网关强制解除平台关系（无需设备在线、不发送MQTT）")
public class GatewayEmergencyUnbindReqVO {
    @NotNull private Long storeId;
    @NotNull private Long gatewayDeviceId;
    /** CHILD_ONLY / ROOM_CASCADE */
    @NotBlank private String mode;
    /** 仅 CHILD_ONLY 要求。 */
    private Long childDeviceId;
    /** 仅 ROOM_CASCADE 要求。 */
    private Long roomId;
    /** POSITION_CASCADE 模式：固定位置 h_room_device_bind.id。 */
    private Long positionBindId;
    /** 预览接口返回的关系快照，用于服务端防并发误删。 */
    @NotBlank private String snapshot;
    /** 仅用于重试幂等，不允许跨操作复用。 */
    @NotBlank private String requestId;
}
