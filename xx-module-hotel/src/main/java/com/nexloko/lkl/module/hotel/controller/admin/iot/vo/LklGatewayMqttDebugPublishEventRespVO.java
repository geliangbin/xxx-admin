package com.nexloko.lkl.module.hotel.controller.admin.iot.vo;

import lombok.Data;
import lombok.EqualsAndHashCode;

import java.util.List;
import java.util.Map;

@Data
@EqualsAndHashCode(callSuper = true)
public class LklGatewayMqttDebugPublishEventRespVO extends LklGatewayMqttDebugPublishRespVO {

    /** BINARY 或 ASCII_HEX_TEXT_COMPAT。 */
    private String payloadEncoding;

    /** 规范的 0x51 协议帧；ASCII 兼容测试时与实际 MQTT payloadHex 不同。 */
    private String protocolPayloadHex;

    private Integer protocolPayloadBytes;
    private Long wireSeconds;
    private String timeEncoding;
    private Long utcSeconds;
    private String utcTime;
    /** 设备北京时间展示文本（不重复加8小时）。 */
    private String chinaTime;
    private Long logId;
    private String logIdHex;
    private String logTypeHex;
    private String logSubTypeHex;
    private String eventName;
    private Integer contentLength;
    private String contentHex;
    private Map<String, Object> decoded;
    private List<String> warnings;
    private String simulationMode;
    private String simulationIngestId;
}
