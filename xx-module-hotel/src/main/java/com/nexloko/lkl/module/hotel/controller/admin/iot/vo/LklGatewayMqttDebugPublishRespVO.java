package com.nexloko.lkl.module.hotel.controller.admin.iot.vo;

import lombok.Data;

import java.util.Map;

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

    /**
     * 浏览器 F12 / Network 专用协议调试信息。
     *
     * <p>前端主界面不再展示 Raw JSON、协议字段拆解等开发信息；
     * 调试人员需要时可直接在 Network 响应中查看该结构。</p>
     */
    private Map<String, Object> protocolDebug;

    /** F1/09 固件选择解析结果；其它命令为空。 */
    private Long firmwareId;
    private String firmwareVersion;
    private String firmwareUrl;
    private String otaContentHex;
}
