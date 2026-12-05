package com.nexloko.lkl.module.hotel.controller.admin.selfiot.vo;

import lombok.Data;

import javax.validation.constraints.NotBlank;
import java.time.LocalDateTime;
import java.util.Map;

@Data
public class SelfIotCommandAckReqDTO {
    private String gatewayMac;
    private String deviceMac;
    @NotBlank private String commandNo;
    /** 2成功 3失败 */
    private Integer status;
    private String resultCode;
    private String resultMsg;
    private LocalDateTime ackTime;
    private Map<String, Object> result;
}
