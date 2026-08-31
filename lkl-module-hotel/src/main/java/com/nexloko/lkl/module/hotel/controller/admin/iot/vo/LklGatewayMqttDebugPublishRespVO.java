package com.nexloko.lkl.module.hotel.controller.admin.iot.vo;

import lombok.Data;

@Data
public class LklGatewayMqttDebugPublishRespVO {
    private String commandNo;
    private Integer status;
    private String resultCode;
    private String resultMsg;
    private String ackMode;
    private String sourceType;
    private String topic;
    private String payloadHex;
    private Integer payloadBytes;
    private Integer qos;
    private Boolean retained;
    private Boolean mqttConnected;
    private String protocolVersion;
    private String subscribeByMqttFx;
    private String serverSubscribe;
    private Long commandId;
    private String commandIdHex;
    private Boolean downlinkTrailerPresent;
    private String checkPasswordHex;
    private String checksumHex;
}
