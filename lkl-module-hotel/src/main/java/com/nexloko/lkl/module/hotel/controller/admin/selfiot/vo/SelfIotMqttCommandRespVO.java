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
    /** 新版协议固定为 false。 */
    private Boolean downlinkTrailerPresent;
    /** 新版协议固定为空。 */
    private String checkPasswordHex;
    /** 新版协议固定为空。 */
    private String checksumHex;
    private String payloadHex;
    private Integer payloadBytes;
}
