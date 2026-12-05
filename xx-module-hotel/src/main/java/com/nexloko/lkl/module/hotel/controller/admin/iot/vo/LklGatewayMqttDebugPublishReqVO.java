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

    /** 4 字节无符号关联ID；为空时使用与真实业务相同的 GatewayCommandIdGenerator 自动生成。 */
    private Long commandId;

    /** 指令类型，例如 F0。payloadHex 为空时必填。 */
    private String cmdTypeHex;

    /** 指令子类型，例如 01。payloadHex 为空时必填。 */
    private String cmdSubTypeHex;

    /**
     * F1/09 网关OTA参考固件ID。
     *
     * <p>服务端会用它重新读取 version 表，校验当前网关兼容性、固件文件与下载URL。
     * 真正的 F1/09 1B wire content 使用 contentHex 手工值；当手工值与 version.version
     * 计算出的正确值不一致时只告警、不拦截，用于测试设备异常值处理。</p>
     */
    private Long firmwareId;

    /**
     * @deprecated 旧版页面手工输入的目标协议版本。
     * 新版 F1/09 不再使用该字段，实际 content 只由 firmwareId 对应的 version.version 转换生成。
     */
    @Deprecated
    private String otaProtocolHex;

    /**
     * @deprecated 更早版本把 F1/09 的 1B 字节命名为 deviceModel。
     * 仅为兼容历史请求保留；新版页面只提交 firmwareId。
     */
    @Deprecated
    private String otaDeviceModelHex;

    /** 指令内容 HEX。contentHex 和 contentText 二选一；F1/09 时必须手工提供 1B HEX。 */
    private String contentHex;

    /** 指令内容文本，后台按 UTF-8 转 byte[]；仅调试配置 WIFI 名称/密码等文本内容时使用。 */
    private String contentText;

    /**
     * 调试组合动作批次号。仅用于审计关联，不参与 0x50 帧编码。
     * 例如 WiFi 名称+密码组合下发时，两条 F0 命令共用同一 batchId。
     */
    private String batchId;

    /** 调试组合动作步骤，例如 WIFI_NAME / WIFI_PASSWORD；仅用于审计，不参与协议编码。 */
    private String batchStep;

    /** 已废弃：新版MQTT下行协议已确认不需要校验密码。传入会被后台拒绝。 */
    private String checkPasswordHex;

    /** 已废弃：新版MQTT下行协议已确认不需要校验位。传入会被后台拒绝。 */
    private String checksumHex;

    private Integer qos = 1;

    private Boolean retained = false;

    /** 正式命令等待ACK/过程结果的最长秒数。 */
    private Integer expireSeconds = 120;
}
