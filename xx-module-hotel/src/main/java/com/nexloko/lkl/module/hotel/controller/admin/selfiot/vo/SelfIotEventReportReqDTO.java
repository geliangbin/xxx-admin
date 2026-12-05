package com.nexloko.lkl.module.hotel.controller.admin.selfiot.vo;

import lombok.Data;

import javax.validation.constraints.NotBlank;
import java.time.LocalDateTime;
import java.util.Map;

@Data
public class SelfIotEventReportReqDTO {
    private String gatewayMac;
    @NotBlank private String deviceMac;
    @NotBlank private String eventName;
    private LocalDateTime reportTime;
    private Map<String, Object> payload;
}
