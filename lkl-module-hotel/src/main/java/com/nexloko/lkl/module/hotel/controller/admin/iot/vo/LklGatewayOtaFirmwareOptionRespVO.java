package com.nexloko.lkl.module.hotel.controller.admin.iot.vo;

import lombok.Data;

/**
 * MQTT 调试台 - 网关 F1/09 OTA 可选固件。
 *
 * <p>固件真实来源固定为 version 表。前端只能选择 versionId，不能自行填写下载 URL；
 * contentHex 由服务端根据当前 F1/09 协议约定从 version.protocol 派生并在下发时再次校验。</p>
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
