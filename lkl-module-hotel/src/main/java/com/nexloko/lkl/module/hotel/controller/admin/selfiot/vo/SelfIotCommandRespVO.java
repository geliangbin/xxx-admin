package com.nexloko.lkl.module.hotel.controller.admin.selfiot.vo;

import lombok.Data;

@Data
public class SelfIotCommandRespVO {
    private String commandNo;
    private Long commandId;
    private Long protocolCommandId;
    private String protocolCommandIdHex;
    private Integer status;
    private String message;
}
