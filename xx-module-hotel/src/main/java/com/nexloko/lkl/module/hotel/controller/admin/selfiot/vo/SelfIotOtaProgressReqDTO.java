package com.nexloko.lkl.module.hotel.controller.admin.selfiot.vo;

import lombok.Data;

import javax.validation.constraints.NotBlank;
import java.time.LocalDateTime;

@Data
public class SelfIotOtaProgressReqDTO {
    @NotBlank private String taskNo;
    private String commandNo;
    private String deviceMac;
    /** 1下发中 2下载中 3升级中 4成功 5失败 7超时 */
    private Integer status;
    private Integer progress;
    private String resultMsg;
    private LocalDateTime reportTime;
}
