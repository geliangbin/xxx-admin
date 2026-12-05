package com.nexloko.lkl.module.hotel.controller.admin.selfiot.vo;

import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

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
    /** 调试查询关联到的原下行 commandId；优先由 matchedCommandNo 反查，普通协议再按 gatewayMac + logId 兜底。 */
    private Long matchedProtocolCommandId;
    private Integer matchedCommandStatus;
    private String matchedCommandResultCode;
    private String matchedCommandResultMsg;
    private LocalDateTime matchedCommandSendTime;
    private LocalDateTime matchedCommandAckTime;
    /** true 表示事件表本身尚未标记，但读侧已由命令终态 + resultCode 严格确认同一回执。 */
    private Boolean ackMatchedByCommandState;
    /** COMMAND_RESPONSE：下行后的设备响应；DEVICE_REPORT：网关/设备主动上报。 */
    private String sourceType;
    private String sourceName;

    /**
     * MQTT 调试页专用的 F0 配置回读视图。
     *
     * <p>当设备 C3/02 真实携带 F0 配置值时，source=DEVICE_READBACK；
     * 当设备只回 C3/02 + len=0 时，调试接口会按 gatewayMac + logId(commandId)
     * 从关联下发命令补齐 F0/01、F0/02 的值，source=MATCHED_DOWNLINK。
     * 这些字段只在 debug 查询场景填充，不改变原始 0x51/rawPayloadHex。</p>
     */
    private String f0ConfigType;
    private String f0ConfigSubType;
    private Integer f0DeclaredLength;
    private Integer f0ValueLength;
    private String f0ValueHex;
    private String f0ValueText;
    private String f0ValueSource;
    private Boolean deviceReturnedF0Value;
    /** F0/02 时直接给调试页展示的 WiFi 密码；普通非 debug 查询不会填充。 */
    private String wifiPassword;

    /**
     * C3/01 “上传全部F0配置”专用的逐项解析结果。
     * 每一项对应一条 F0/subType/len/value 记录，顺序与设备原始 content 完全一致。
     */
    private Integer f0ConfigurationCount;
    private List<Map<String, Object>> f0Configurations;

    private String payloadJson;
    private LocalDateTime reportTime;
    private LocalDateTime receiveTime;
}
