package com.nexloko.lkl.module.hotel.service.iot.command;

import lombok.Data;
import lombok.EqualsAndHashCode;

import java.util.Map;

/**
 * 显式协议指令请求。
 *
 * <p>支持两种模式：</p>
 * <ul>
 *     <li>payloadHex：完整0x50下行帧；</li>
 *     <li>commandId + cmdTypeHex + cmdSubTypeHex + contentHex/contentText：公共 Service 统一组帧。</li>
 * </ul>
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class GatewayDynamicCommandRequest extends GatewayCommandRequest {

    private String payloadHex;
    private Long commandId;
    private String cmdTypeHex;
    private String cmdSubTypeHex;
    private String contentHex;
    private String contentText;

    /**
     * 业务侧附加审计元数据。不会参与协议组帧，只写入 h_self_iot_command.payload_json。
     * 例如 F1/09 可记录 versionId、固件版本、下载URL、MD5 等。
     */
    private Map<String, Object> businessMetadata;
}

