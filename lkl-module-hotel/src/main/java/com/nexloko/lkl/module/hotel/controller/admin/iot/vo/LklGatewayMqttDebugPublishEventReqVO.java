package com.nexloko.lkl.module.hotel.controller.admin.iot.vo;

import lombok.Data;

import javax.validation.constraints.NotBlank;

/**
 * MQTT 网关调试上行发布请求。
 *
 * <p>两种用法：</p>
 * <ul>
 *     <li>直接传完整 payloadHex：必须是 51 开头的完整上行帧。</li>
 *     <li>传 logTypeHex/logSubTypeHex/contentHex 或 contentText：后台自动补齐 UTC、logId 和 len。</li>
 * </ul>
 */
@Data
public class LklGatewayMqttDebugPublishEventReqVO {

    @NotBlank(message = "productKey不能为空")
    private String productKey;

    @NotBlank(message = "gatewayMac不能为空")
    private String gatewayMac;

    /** 完整上行帧 HEX；非空时优先于其余组帧字段。 */
    private String payloadHex;

    /** 标准UTC Unix秒（不是设备编码值）；组装0x51时后台+28800编码；为空时取当前UTC。 */
    private Long utcSeconds;

    /** 4 字节无符号日志流水号；为空时使用 1。 */
    private Long logId = 1L;

    /** 日志类型，例如 C1/C2/C3/C4/C5/CF。 */
    private String logTypeHex;

    /** 日志子类型，例如 01。 */
    private String logSubTypeHex;

    /** 日志 content HEX；与 contentText 同时存在时优先使用。 */
    private String contentHex;

    /** 日志 content 文本，后台按 UTF-8 转 byte[]。 */
    private String contentText;

    /**
     * true 时故意按 ASCII HEX 文本发布，用来复现 mqtt.fx Plain/Text 模式并验证兼容解析；
     * 正常测试和正式设备必须保持 false。
     */
    private Boolean publishAsHexText = false;

    private Integer qos = 1;

    private Boolean retained = false;

    /** OBSERVE_ONLY只验证MQTT接收与协议解析；BUSINESS_FLOW会进入真实业务处理链路。 */
    private String simulationMode = "OBSERVE_ONLY";
}
