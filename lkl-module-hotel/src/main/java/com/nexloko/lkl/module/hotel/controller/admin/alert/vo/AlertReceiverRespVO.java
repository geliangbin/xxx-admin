package com.nexloko.lkl.module.hotel.controller.admin.alert.vo;

import com.nexloko.lkl.framework.common.pojo.PageParam;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import org.springframework.format.annotation.DateTimeFormat;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;
import java.time.LocalDateTime;

import static com.nexloko.lkl.framework.common.util.date.DateUtils.FORMAT_YEAR_MONTH_DAY_HOUR_MINUTE_SECOND;

@Schema(description = "管理后台 - 告警接收人 Response VO")
@Data
public class AlertReceiverRespVO {
    private Long id;
    private Long storeId;
    private Long userId;
    private String receiverName;
    private String phone;
    private String roleName;
    private Integer enableStatus;
    private String receiveEventTypes;
    private String receiveLevels;
    private String remark;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
