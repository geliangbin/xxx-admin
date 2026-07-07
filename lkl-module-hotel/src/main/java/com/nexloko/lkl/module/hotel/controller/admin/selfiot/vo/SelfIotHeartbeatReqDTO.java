package com.nexloko.lkl.module.hotel.controller.admin.selfiot.vo;

import lombok.Data;

import javax.validation.constraints.NotBlank;
import java.time.LocalDateTime;
import java.util.Map;

@Data
public class SelfIotHeartbeatReqDTO {
    private String gatewayMac;
    @NotBlank private String deviceMac;
    private Integer onlineStatus = 1;
    private Integer signalStrength;
    private String firmwareVersion;
    private String hardwareVersion;
    private String protocolVersion;
    private LocalDateTime reportTime;
    private Map<String, Object> payload;
}
