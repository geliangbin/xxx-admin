package com.nexloko.lkl.module.hotel.controller.admin.iot.vo;

import lombok.Data;

/**
 * MQTT 调试台输入 MAC 后的设备身份快照。
 *
 * <p>该对象专门用于“输入框动态识别”，不复用在线状态 VO：
 * 设备身份回答的是“这是谁”，在线状态回答的是“现在是否在线”。</p>
 */
@Data
public class LklGatewayMqttDebugDeviceIdentityRespVO {

    /** 用户原始输入，便于前端在请求竞态时确认响应属于哪一次输入。 */
    private String inputMac;

    /** 标准化后的 12 位大写无分隔 MAC。 */
    private String normalizedMac;

    /** MAC 是否符合 6 字节 HEX 格式。 */
    private boolean validMac;

    /** 当前输入框期望类型：GATEWAY / LOCK。 */
    private String expectedType;

    /** 是否在 h_device 中找到未删除设备。 */
    private boolean deviceFound;

    private Long deviceId;
    private Integer deviceType;
    private String deviceTypeName;

    /** GATEWAY / LOCK / OTHER / UNKNOWN。 */
    private String actualType;

    /** h_device_model.product_name；无型号主数据时为空。 */
    private String modelName;

    /** h_device.product_name，作为历史数据兼容展示名称。 */
    private String productName;

    private Long modelId;
    private String protocolVersion;
    private String hardwareVersion;
    private String firmwareVersion;

    /** h_device.online_status=1。在线判断仍以 EMQX 会话查询为准。 */
    private boolean online;
    private Integer onlineStatus;
    private Integer activationStatus;
    private Integer bindStatus;
    private Integer deviceStatus;

    /** 当前输入是否满足期望类型，可以允许继续使用该 MAC。 */
    private boolean accepted;

    /** INVALID_MAC / DEVICE_NOT_FOUND / TYPE_MISMATCH / MODEL_TYPE_MISMATCH / MODEL_NOT_FOUND / ACCEPTED。 */
    private String code;

    /** 给用户直接看的中文说明，前端不得再拼接相反语义。 */
    private String message;

    public String getDisplayProductName() {
        if (modelName != null && !modelName.trim().isEmpty()) {
            return modelName;
        }
        if (productName != null && !productName.trim().isEmpty()) {
            return productName;
        }
        return "型号未配置";
    }
}
