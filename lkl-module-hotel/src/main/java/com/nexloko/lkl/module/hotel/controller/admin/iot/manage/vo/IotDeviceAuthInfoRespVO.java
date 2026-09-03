package com.nexloko.lkl.module.hotel.controller.admin.iot.manage.vo;
import lombok.Data;
@Data public class IotDeviceAuthInfoRespVO {
    private String clientId;
    private String username;
    private String password;
    private String productKey;
    private String deviceMac;
    private String topicPrefix;
    private String topicFilter;
}
