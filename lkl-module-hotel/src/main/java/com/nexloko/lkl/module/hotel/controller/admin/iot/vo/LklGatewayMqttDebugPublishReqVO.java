package com.nexloko.lkl.module.hotel.controller.admin.iot.vo;

import lombok.Data;

import javax.validation.constraints.NotBlank;

/**
 * MQTT 网关调试发布请求。
 *
 * <p>两种用法：</p>
 * <ul>
 *     <li>直接传完整 payloadHex：必须是 50 开头的完整下行帧。</li>
 *     <li>传 commandId/cmdTypeHex/cmdSubTypeHex/contentHex 或 contentText：后台自动组帧。</li>
 * </ul>
 */
@Data
public class LklGatewayMqttDebugPublishReqVO {

    @NotBlank(message = "productKey不能为空")
    private String productKey;

    @NotBlank(message = "gatewayMac不能为空")
    private String gatewayMac;

    /** 完整下行帧 HEX；非空时优先于其余组帧字段。 */
    private String payloadHex;

    /** 4 字节无符号指令 ID；为空时使用后台当前 UTC 秒。 */
    private Long commandId;

    /** 指令类型，例如 F0。payloadHex 为空时必填。 */
    private String cmdTypeHex;

    /** 指令子类型，例如 01。payloadHex 为空时必填。 */
    private String cmdSubTypeHex;

    /** 指令内容 HEX。contentHex 和 contentText 二选一；都为空时内容长度为0。 */
    private String contentHex;

    /** 指令内容文本，后台按 UTF-8 转 byte[]；仅调试配置 WIFI 名称/密码等文本内容时使用。 */
    private String contentText;

    /**  完整帧尾部的3字节校验密码；与 checksumHex 必须同时填写。 */
    private String checkPasswordHex;

    /**  完整帧尾部的1字节校验位；与 checkPasswordHex 必须同时填写。 */
    private String checksumHex;

    private Integer qos = 1;

    private Boolean retained = false;
}
