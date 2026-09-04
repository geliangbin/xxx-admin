package com.nexloko.lkl.module.hotel.controller.admin.selfiot.vo;

import lombok.Data;

import java.time.LocalDateTime;

/** 自有 IoT OTA 任务状态。 */
@Data
public class SelfIotOtaTaskRespVO {
    private String taskNo;
    private String commandNo;
    /** 1已下发 2下载中 3升级中 4成功 5失败 7超时（无后台定时扫描） */
    private Integer status;
    private Integer progress;
    private String message;
    private Long firmwareId;
    private Long bindId;
    private Long deviceId;
    private String deviceMac;
    private String upgradeMode;
    private String oldVersion;
    private String targetVersion;
    private LocalDateTime startTime;
    private LocalDateTime finishTime;
    private LocalDateTime createTime;
}
