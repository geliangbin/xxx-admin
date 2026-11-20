package com.nexloko.lkl.module.hotel.controller.admin.writecard.vo;

import lombok.Data;

@Data
public class WriteCardPasswordPrepareRespVO {
    private String operationId;
    private String commandId;
    private String commandBodyHex;
    private Integer sector;
    private String oldPassword;
    private String newPassword;
}
