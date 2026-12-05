package com.nexloko.lkl.module.hotel.controller.admin.alert.vo;

import com.nexloko.lkl.framework.common.pojo.PageParam;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import org.springframework.format.annotation.DateTimeFormat;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;
import java.time.LocalDateTime;

import static com.nexloko.lkl.framework.common.util.date.DateUtils.FORMAT_YEAR_MONTH_DAY_HOUR_MINUTE_SECOND;

@Schema(description = "管理后台 - 飞房/异常预警规则 Response VO")
@Data
public class AlertRuleRespVO {
    private Long id;
    private Long storeId;
    private String ruleName;
    private String eventType;
    private Integer enableStatus;
    private Integer eventLevel;
    private Integer timeWindowMinutes;
    private Integer thresholdCount;
    private Integer silenceMinutes;
    private Integer notifyWechat;
    private Integer notifySms;
    private String templateId;
    private String detailUrl;
    private String remark;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
