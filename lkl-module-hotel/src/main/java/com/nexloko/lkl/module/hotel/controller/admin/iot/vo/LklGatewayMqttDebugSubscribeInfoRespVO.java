package com.nexloko.lkl.module.hotel.controller.admin.iot.vo;

import lombok.Data;

@Data
public class LklGatewayMqttDebugSubscribeInfoRespVO {
    private String serviceTopic;
    private String eventTopic;
    /** 当前运行实例真实配置的 shared event subscription；不要再用默认 group 误导联调。 */
    private String serverSharedEventTopic;
    private String serverSharedGroup;
    private Integer heartbeatIntervalSeconds;
    private Integer heartbeatMissThreshold;
    private String mqttFxGatewaySubscribeTopic;
    private String mqttFxGatewayPublishTopic;
    private String exampleDownlinkPayloadHex;
    private String exampleUplinkPayloadHex;
}
