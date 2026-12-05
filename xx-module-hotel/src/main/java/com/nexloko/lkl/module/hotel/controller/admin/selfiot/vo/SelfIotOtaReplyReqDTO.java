package com.nexloko.lkl.module.hotel.controller.admin.selfiot.vo;

import lombok.Data;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;
import java.time.LocalDateTime;

/**
 * 设备 OTA 完成回执。
 *
 * <p>不依赖 OTA taskNo。设备/父网关直接携带实际目标设备 MAC 和升级后的版本号回报，
 * 后台仅在 success=true 时更新设备当前版本。</p>
 */
@Data
public class SelfIotOtaReplyReqDTO {
    /** 实际升级目标设备 MAC：网关升级填网关 MAC；子设备升级填子设备 MAC。 */
    @NotBlank
    private String deviceMac;
    /** 子设备升级时建议必传父网关 MAC，用于校验当前有效拓扑关系。 */
    private String gatewayMac;
    @NotNull
    private Boolean success;
    /** success=true 时必须携带设备升级后真实上报的版本号。 */
    private String firmwareVersion;
    private String resultCode;
    private String resultMsg;
    private LocalDateTime reportTime;
}
