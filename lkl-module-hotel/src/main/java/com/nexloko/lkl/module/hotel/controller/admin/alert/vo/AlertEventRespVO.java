package com.nexloko.lkl.module.hotel.controller.admin.alert.vo;

import com.nexloko.lkl.framework.common.pojo.PageParam;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import org.springframework.format.annotation.DateTimeFormat;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;
import java.time.LocalDateTime;

import static com.nexloko.lkl.framework.common.util.date.DateUtils.FORMAT_YEAR_MONTH_DAY_HOUR_MINUTE_SECOND;

@Schema(description = "管理后台 - 飞房/异常告警事件 Response VO")
@Data
public class AlertEventRespVO {
    private Long id;
    private Long storeId;
    private Long roomId;
    private String roomNo;
    private String deviceMac;
    private String eventType;
    private Integer eventLevel;
    private String eventTitle;
    private String eventContent;
    private Long sourceLogId;
    private String sourceMongoId;
    private String messageId;
    private LocalDateTime eventTime;
    private Integer status;
    private Integer notifyStatus;
    private Long handleUserId;
    private String handleUserName;
    private LocalDateTime handleTime;
    private String handleRemark;
    private LocalDateTime createTime;
}
