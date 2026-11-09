package com.nexloko.lkl.module.hotel.controller.app.iot.gateway.vo;

import lombok.Data;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;

/** 官方协议要求WiFi名称F0/01与密码F0/02配套下发。 */
@Data
public class AppGatewayWifiConfigReqVO {
    @NotNull private Long storeId;
    @NotNull private Long gatewayDeviceId;
    @NotBlank private String wifiName;
    @NotBlank private String wifiPassword;
}
