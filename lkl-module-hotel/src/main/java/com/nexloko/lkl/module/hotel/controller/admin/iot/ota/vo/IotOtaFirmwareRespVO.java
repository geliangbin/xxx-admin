package com.nexloko.lkl.module.hotel.controller.admin.iot.ota.vo;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 自有 IoT OTA 固件返回对象，字段保持与现有前端 IoTOtaFirmware 一致。
 */
@Data
public class IotOtaFirmwareRespVO {

    private Long id;
    private String name;
    private String description;
    private String version;
    private Long productId;
    private String productName;
    private String fileUrl;
    private Integer otaVersionCode;
    private Long fileSize;
    private String fileDigestAlgorithm;
    private String fileDigestValue;
    private LocalDateTime createTime;
}
