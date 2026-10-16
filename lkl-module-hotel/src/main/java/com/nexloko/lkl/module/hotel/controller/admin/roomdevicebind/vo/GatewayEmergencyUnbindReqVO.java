package com.nexloko.lkl.module.hotel.controller.admin.roomdevicebind.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;
import javax.validation.constraints.Size;

/** Explicit administrative platform-only cleanup. Never publishes an MQTT command. */
@Data
@Schema(description = "网关强制解除平台关系（无需设备在线）")
public class GatewayEmergencyUnbindReqVO {
    @NotNull private Long storeId;
    @NotNull private Long gatewayDeviceId;
    /** CHILD_ONLY / ROOM_CASCADE */
    @NotBlank private String mode;
    /** Required for CHILD_ONLY. */
    private Long childDeviceId;
    /** Required for ROOM_CASCADE. */
    private Long roomId;
    @NotBlank private String snapshot;
    /** Entire gateway MAC must be typed manually. */
    @NotBlank private String confirmMac;
    /** DAMAGED / WRONG_BIND / REPLACEMENT / OTHER */
    @NotBlank private String reasonType;
    @NotBlank @Size(min = 8, max = 500) private String reason;
    @NotBlank private String requestId;
}
