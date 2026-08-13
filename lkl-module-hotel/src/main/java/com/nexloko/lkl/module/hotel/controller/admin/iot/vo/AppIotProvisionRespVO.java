package com.nexloko.lkl.module.hotel.controller.admin.iot.vo;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * ESP32 免烧录三元组响应 VO。
 *
 * <p>注意：最终接口外层使用 CommonResult 统一返回；本 VO 只放 data 内部的三元组字段。</p>
 */
@Schema(description = "App - ESP32免烧录三元组响应 VO")
@Data
public class AppIotProvisionRespVO {

    @Schema(description = "设备MAC，大写无分隔", example = "DC0D3080D2EA")
    @JsonProperty("device_mac")
    private String deviceMac;

    @Schema(description = "设备密钥，设备端作为 MQTT password 使用", example = "c2615b04240ce7641dc4561577e38584")
    @JsonProperty("device_secret")
    private String deviceSecret;

    @Schema(description = "MQTT 产品Key，最终 Topic 使用 sys/${product_key}/${device_mac}/thing/...", example = "5727c73c")
    @JsonProperty("product_key")
    private String productKey;

}
