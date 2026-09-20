package com.nexloko.lkl.module.hotel.controller.admin.iot.vo;

import lombok.Data;

/**
 * MQTT 联调：WiFi 名称 + WiFi 密码组合下发结果。
 *
 * <p>注意：MQTT 发布是不可回滚的。若 F0/01 已成功投递而 F0/02 失败，
 * complete=false，同时保留 wifiNameCommand，便于前端明确提示“部分下发”。</p>
 */
@Data
public class LklGatewayMqttDebugWifiConfigRespVO {

    /** 本次组合动作的批次号，同时写入两条命令的 businessMetadata。 */
    private String batchId;

    /** 两条真实协议命令是否都已完成服务端投递。 */
    private Boolean complete;

    /** 已成功进入公共 GatewayCommandService 并完成投递的条数，取值 0~2。 */
    private Integer successCount;

    /** 固定顺序说明。 */
    private String dispatchOrder;

    /** 部分失败时标识失败步骤，例如 F0/02。 */
    private String failedStep;

    /** 部分失败错误说明；不会包含 WiFi 密码明文。 */
    private String errorMessage;

    private LklGatewayMqttDebugPublishRespVO wifiNameCommand;

    private LklGatewayMqttDebugPublishRespVO wifiPasswordCommand;
}
