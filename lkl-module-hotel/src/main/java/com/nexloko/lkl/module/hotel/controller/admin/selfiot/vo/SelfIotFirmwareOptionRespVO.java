package com.nexloko.lkl.module.hotel.controller.admin.selfiot.vo;

import lombok.Data;

/** 设备 OTA 可选固件。数据源统一为 version 产品固件仓库。 */
@Data
public class SelfIotFirmwareOptionRespVO {
    private Long id;
    private String firmwareName;
    private Long categoryId;
    private String categoryName;
    private Long productId;
    private Long modelId;
    private Integer deviceType;
    private String productName;
    private String hardwareVersion;
    private String protocolVersion;
    private String firmwareVersion;
    private Integer otaVersionCode;
    private String fileUrl;
    private Long fileSize;
    private String fileMd5;
    private String upgradeMode;
}
