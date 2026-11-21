package com.nexloko.lkl.module.hotel.controller.admin.writecard.vo;

import lombok.Data;
import lombok.ToString;

@Data
public class WriteCardPasswordTargetRespVO {
    private Long storeId;
    private Integer sector;
    @ToString.Exclude private String newPassword;
    @ToString.Exclude private String targetDigest;
}
