package com.nexloko.lkl.module.hotel.controller.admin.iot.manage.vo;
import lombok.Data; import java.time.LocalDateTime;
@Data public class IotDevicePropertyHistoryRespVO {
    private Long id;
    private String identifier;
    private Object value;
    private LocalDateTime reportTime;
    private String source;
}
