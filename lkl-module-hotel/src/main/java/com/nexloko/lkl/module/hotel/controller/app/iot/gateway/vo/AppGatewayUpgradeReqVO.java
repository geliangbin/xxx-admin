package com.nexloko.lkl.module.hotel.controller.app.iot.gateway.vo;

import lombok.Data;
import javax.validation.constraints.NotNull;

@Data
public class AppGatewayUpgradeReqVO {
    @NotNull private Long storeId;
    @NotNull private Long gatewayDeviceId;
    /** 固件版本记录ID，生产允许为空由原有OTA服务选择release。 */
    private Long versionId;
}
