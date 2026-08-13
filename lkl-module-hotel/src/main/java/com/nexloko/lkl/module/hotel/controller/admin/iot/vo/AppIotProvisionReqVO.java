package com.nexloko.lkl.module.hotel.controller.admin.iot.vo;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import javax.validation.constraints.NotBlank;

/**
 * ESP32 免烧录三元组请求 VO。
 */
@Schema(description = "App - ESP32免烧录三元组请求 VO")
@Data
public class AppIotProvisionReqVO {

    /**
     * 硬件只传 device_mac。兼容 deviceMac 写法。
     */
    @Schema(description = "设备MAC，支持 DC0D3080D2EA / DC:0D:30:80:D2:EA / DC-0D-30-80-D2-EA",
            requiredMode = Schema.RequiredMode.REQUIRED,
            example = "DC0D3080D2EA")
    @NotBlank(message = "device_mac不能为空")
    @JsonProperty("device_mac")
    @JsonAlias({"deviceMac", "mac", "deviceMAC"})
    private String deviceMac;

}
