package com.nexloko.lkl.module.hotel.controller.admin.iot.vo;

import lombok.Data;

@Data
public class LklGatewayMqttDebugSubscribeInfoRespVO {
    private String serviceTopic;
    private String eventTopic;
    private String serverSharedEventTopic;
    private String mqttFxGatewaySubscribeTopic;
    private String mqttFxGatewayPublishTopic;
    private String exampleDownlinkPayloadHex;
    private String exampleUplinkPayloadHex;
}
