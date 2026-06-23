package com.nexloko.lkl.module.hotel.controller.admin.alert.vo;

import com.nexloko.lkl.framework.common.pojo.PageParam;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import org.springframework.format.annotation.DateTimeFormat;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;
import java.time.LocalDateTime;

import static com.nexloko.lkl.framework.common.util.date.DateUtils.FORMAT_YEAR_MONTH_DAY_HOUR_MINUTE_SECOND;

@Schema(description = "管理后台 - 推送记录 Response VO")
@Data
public class NotifyRecordRespVO {
    private Long id;
    private Long storeId;
    private Long alertEventId;
    private String channel;
    private Long receiverUserId;
    private String receiverName;
    private String receiverPhone;
    private String openid;
    private String templateId;
    private String templateData;
    private Integer sendStatus;
    private LocalDateTime sendTime;
    private String failReason;
    private Integer retryCount;
    private LocalDateTime nextRetryTime;
    private LocalDateTime createTime;
}
