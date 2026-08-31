package com.nexloko.lkl.module.hotel.controller.admin.selfiot.vo;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * MQTT 调试台下行命令历史。
 *
 * <p>数据直接来自 h_self_iot_command，确保页面刷新后仍可看到正式命令记录、
 * 真实 0x50 Payload、发送/ACK 时间及最终结果。</p>
 */
@Data
public class SelfIotMqttCommandHistoryRespVO {

    private Long id;
    private String commandNo;
    private Long protocolCommandId;
    private String protocolCommandIdHex;
    private Long storeId;
    private Long roomId;
    private Long bindId;
    private Long deviceId;
    private String deviceMac;
    private Long gatewayDeviceId;
    private String gatewayMac;
    private String commandType;
    private String commandName;
    private String action;
    private String ackMode;
    private String sourceType;
    private Integer status;
    private String statusName;

    /** 0x50 协议字段。 */
    private String cmdType;
    private String cmdSubType;
    private String contentHex;
    private Integer contentLength;
    private String payloadHex;
    private Integer payloadBytes;
    private String topic;

    /** 数据库保留的完整命令/结果信息。 */
    private String payloadJson;
    private String resultCode;
    private String resultMsg;
    private String resultJson;
    private LocalDateTime createTime;
    private LocalDateTime sendTime;
    private LocalDateTime ackTime;
    private LocalDateTime expireTime;
    private LocalDateTime updateTime;
}
