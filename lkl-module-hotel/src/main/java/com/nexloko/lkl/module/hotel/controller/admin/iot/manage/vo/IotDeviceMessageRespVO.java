package com.nexloko.lkl.module.hotel.controller.admin.iot.manage.vo;
import lombok.Data; import java.time.LocalDateTime;
@Data public class IotDeviceMessageRespVO {
    private Long id;
    private Long deviceId;
    private Long gatewayDeviceId;
    private String requestId;
    private String method;
    private Boolean upstream;
    private Boolean reply;
    private Object params;
    private Integer code;
    private String msg;
    private Object data;
    private String rawHex;
    private String source;
    private LocalDateTime reportTime;
    private LocalDateTime ts;
    private LocalDateTime createTime;
}
