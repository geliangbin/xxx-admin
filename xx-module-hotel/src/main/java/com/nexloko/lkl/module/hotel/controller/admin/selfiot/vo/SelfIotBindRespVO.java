package com.nexloko.lkl.module.hotel.controller.admin.selfiot.vo;

import lombok.Data;

@Data
public class SelfIotBindRespVO {
    private Long bindId;
    private Long deviceId;
    private String deviceMac;
    private String message;
}
