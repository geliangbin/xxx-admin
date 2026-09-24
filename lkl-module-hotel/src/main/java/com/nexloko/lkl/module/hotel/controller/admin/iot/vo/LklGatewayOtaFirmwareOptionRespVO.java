package com.nexloko.lkl.module.hotel.controller.admin.iot.vo;

import lombok.Data;

/**
 * MQTT 调试台 - 网关 F1/09 OTA 可选固件。
 *
 * <p>固件真实来源固定为 version 表。前端只能选择 versionId，不能自行填写下载 URL；
 * F1/09 的 contentHex 由 version.version（固件版本）转换为 1B HEX，例如 v2.3 -> 23；
 * version.deviceModel 用于匹配当前网关 hardwareVersion，下发时服务端会再次校验。</p>
 */
@Data
public class LklGatewayOtaFirmwareOptionRespVO {

    private Long versionId;
    private String alias;
    private String firmwareVersion;
    private String protocolVersion;
    private String hardwareVersion;
    private String releaseType;
    private String fileUrl;
    private Long fileSizeBytes;
    private String fileMd5;

    /** F1/09 实际下发的 1B content，HEX 两位。 */
    private String contentHex;

    /** 当前记录是否具备下发条件。 */
    private Boolean selectable;
    private String unavailableReason;
}
