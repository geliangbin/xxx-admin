package com.nexloko.lkl.module.hotel.controller.admin.writecard.vo;

import lombok.Data;

@Data
public class WriteCardPasswordPrepareRespVO {
    private String operationId;
    private String commandId;
    private String evidenceMode;
    private String oldReadCommandId;
    private String newReadCommandId;
    @lombok.ToString.Exclude
    private String commandBodyHex;
    private Integer sector;
    @lombok.ToString.Exclude
    private String oldPassword;
    @lombok.ToString.Exclude
    private String newPassword;
}
