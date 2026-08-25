package com.nexloko.lkl.module.hotel.controller.admin.selfiot.vo;

import lombok.Data;
import lombok.EqualsAndHashCode;

/** 动态 MQTT 指令下发结果及最终二进制帧预览。 */
@Data
@EqualsAndHashCode(callSuper = true)
public class SelfIotMqttCommandRespVO extends SelfIotCommandRespVO {
    private String productKey;
    private String gatewayMac;
    private String targetMac;
    private String topic;
    private String cmdType;
    private String cmdSubType;
    private String contentHex;
    private Integer contentLength;
    private Boolean downlinkTrailerPresent;
    private String checkPasswordHex;
    private String checksumHex;
    private String payloadHex;
    private Integer payloadBytes;
}
