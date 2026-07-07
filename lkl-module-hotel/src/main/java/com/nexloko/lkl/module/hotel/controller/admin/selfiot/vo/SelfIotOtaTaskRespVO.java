package com.nexloko.lkl.module.hotel.controller.admin.selfiot.vo;

import lombok.Data;

@Data
public class SelfIotOtaTaskRespVO {
    private String taskNo;
    private String commandNo;
    private Integer status;
    private Integer progress;
    private String message;
}
