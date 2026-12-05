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
    @Schema(description = "关联告警房间号")
    private String roomNo;
    @Schema(description = "关联告警事件类型")
    private String eventType;
    @Schema(description = "关联告警等级")
    private Integer eventLevel;
    @Schema(description = "关联告警标题")
    private String eventTitle;
    @Schema(description = "关联告警简明说明，不含内部技术证据")
    private String eventBrief;
    @Schema(description = "关联告警处理状态")
    private Integer eventStatus;
    @Schema(description = "关联告警发生时间")
    private LocalDateTime eventTime;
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
