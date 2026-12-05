package com.nexloko.lkl.module.hotel.controller.app.iot.gateway.vo;

import lombok.Data;
import java.time.LocalDateTime;

@Data
public class AppGatewayCommandStatusRespVO {
    private String commandNo;
    private Long protocolCommandId;
    /** 0待发/1已投递待回执/2设备业务成功/3失败或超时，具体以resultCode为准。 */
    private Integer status;
    private String ackMode;
    private String resultCode;
    private String resultMsg;
    private LocalDateTime sendTime;
    private LocalDateTime ackTime;
    private LocalDateTime expireTime;
}
