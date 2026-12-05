package com.nexloko.lkl.module.hotel.controller.admin.selfiot.vo;

import lombok.Data;

/** OTA 即时下发结果；当前阶段不创建 OTA 任务/升级记录。 */
@Data
public class SelfIotUpgradeRespVO {
    private String requestNo;
    /** gateway / subdevice */
    private String targetType;
    private Long deviceId;
    private String deviceMac;
    private Long gatewayDeviceId;
    private String gatewayMac;
    private Integer positionNo;
    private String hardwareVersion;
    private String currentVersion;
    private Long versionId;
    private String targetVersion;
    private String releaseType;
    private String fileUrl;
    private Long fileSize;
    private String fileMd5;
    private String topic;
    private String protocol;
    private String message;
}
