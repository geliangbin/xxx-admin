package com.nexloko.lkl.module.hotel.controller.admin.alert.vo;

import com.nexloko.lkl.framework.common.pojo.PageParam;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import org.springframework.format.annotation.DateTimeFormat;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;
import java.time.LocalDateTime;

import static com.nexloko.lkl.framework.common.util.date.DateUtils.FORMAT_YEAR_MONTH_DAY_HOUR_MINUTE_SECOND;

@Schema(description = "管理后台 - 飞房/异常告警事件分页 Request VO")
@Data
public class AlertEventPageReqVO extends PageParam {
    private Long storeId;
    private Long roomId;
    private String roomNo;
    private String deviceMac;
    private String eventType;
    /** 可选：排除指定事件类型，仅用于按业务入口筛选列表；不修改任何告警记录。 */
    @Schema(description = "排除的事件类型，例如 SUSPECTED_FLY_ROOM")
    private String excludeEventType;
    private Integer eventLevel;
    private Integer status;
    private Integer notifyStatus;
    @DateTimeFormat(pattern = FORMAT_YEAR_MONTH_DAY_HOUR_MINUTE_SECOND)
    private LocalDateTime[] eventTime;
    @DateTimeFormat(pattern = FORMAT_YEAR_MONTH_DAY_HOUR_MINUTE_SECOND)
    private LocalDateTime[] createTime;
}
