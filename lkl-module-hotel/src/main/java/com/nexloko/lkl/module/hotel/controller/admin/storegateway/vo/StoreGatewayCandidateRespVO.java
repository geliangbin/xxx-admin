package com.nexloko.lkl.module.hotel.controller.admin.storegateway.vo;

import lombok.Data;

/** 管理后台固定位置绑定时使用的最小设备候选信息；不返回敏感设备详情。 */
@Data
public class StoreGatewayCandidateRespVO {
    private Long id;
    private String deviceMac;
    private String deviceName;
    private String hardwareVersion;
    private Integer onlineStatus;
}
