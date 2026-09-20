package com.nexloko.lkl.module.hotel.controller.admin.iot.vo;

import lombok.Data;

import javax.validation.constraints.NotBlank;

/**
 * MQTT 联调：WiFi 名称 + WiFi 密码组合下发请求。
 *
 * <p>该请求不是新增设备侧 F0 子类型。服务端会严格按协议顺序拆成两条真实下行：</p>
 * <ol>
 *     <li>F0/01：配置 WiFi 名称；</li>
 *     <li>F0/02：配置 WiFi 密码。</li>
 * </ol>
 */
@Data
public class LklGatewayMqttDebugWifiConfigReqVO {

    @NotBlank(message = "productKey不能为空")
    private String productKey;

    @NotBlank(message = "gatewayMac不能为空")
    private String gatewayMac;

    @NotBlank(message = "wifiName不能为空")
    private String wifiName;

    @NotBlank(message = "wifiPassword不能为空")
    private String wifiPassword;

    private Integer qos = 1;

    private Boolean retained = false;

    /** 两条真实 F0 命令各自的最大等待秒数。 */
    private Integer expireSeconds = 120;
}
