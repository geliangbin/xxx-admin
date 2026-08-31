package com.nexloko.lkl.module.hotel.controller.admin.selfiot.vo;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 管理后台 MQTT 上行事件查询结果。
 *
 * <p>用于 lkl-admin-vue3 联调控制台展示真实网关发到 event Topic 的 0x51 原始帧、
 * 类型/子类型、ACK 关联结果和后台解析 JSON。</p>
 */
@Data
public class SelfIotMqttEventRespVO {

    private Long id;
    private Long deviceId;
    private String deviceMac;
    private Long storeId;
    private Long roomId;
    private Long bindId;
    private String gatewayMac;
    private String productKey;
    private String topic;
    private String eventType;
    private String eventName;
    private String eventCode;
    private String eventCategory;
    private Long logId;
    private String logIdHex;
    private String logType;
    private String logSubType;
    private String contentHex;
    private String rawPayloadHex;
    private Boolean commandAckMatched;
    private String matchedCommandNo;
    /** COMMAND_RESPONSE：下行后的设备响应；DEVICE_REPORT：网关/设备主动上报。 */
    private String sourceType;
    private String sourceName;
    private String payloadJson;
    private LocalDateTime reportTime;
    private LocalDateTime receiveTime;
}
