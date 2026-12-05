package com.nexloko.lkl.module.hotel.controller.admin.iot.vo;

import lombok.Data;

/**
 * F1/09 OTA 设备侧下载清单。
 *
 * <p>F1/09 wire content 仍保持 1B versionByte；该字节由 version.version 固件版本转换得到。网关收到版本字节后通过该清单
 * 获取 version.url，避免在固件中硬编码 MinIO 路径或按版本号自行猜 URL。</p>
 */
@Data
public class LklGatewayOtaManifestRespVO {
    private String gatewayMac;
    private Long versionId;
    private String firmwareVersion;
    private String protocolVersion;
    private String contentHex;
    private String fileUrl;
    private String fileMd5;
    private Long fileSizeBytes;
    private Boolean reachable;
    private Integer httpStatus;
}
