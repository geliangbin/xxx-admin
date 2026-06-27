package com.nexloko.lkl.module.hotel.controller.admin.alert.vo;

import com.nexloko.lkl.framework.common.pojo.PageParam;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import org.springframework.format.annotation.DateTimeFormat;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;
import java.time.LocalDateTime;

import static com.nexloko.lkl.framework.common.util.date.DateUtils.FORMAT_YEAR_MONTH_DAY_HOUR_MINUTE_SECOND;

@Schema(description = "管理后台 - 飞房/异常预警规则保存 Request VO")
@Data
public class AlertRuleSaveReqVO {
    @Schema(description = "ID") private Long id;
    @Schema(description = "门店ID，为空表示全局规则") private Long storeId;
    @Schema(description = "规则名称", requiredMode = Schema.RequiredMode.REQUIRED) @NotBlank(message = "规则名称不能为空") private String ruleName;
    @Schema(description = "事件类型", requiredMode = Schema.RequiredMode.REQUIRED) @NotBlank(message = "事件类型不能为空") private String eventType;
    @Schema(description = "启用状态 0禁用 1启用", requiredMode = Schema.RequiredMode.REQUIRED) @NotNull(message = "启用状态不能为空") private Integer enableStatus;
    @Schema(description = "事件等级 1提醒 2预警 3严重", requiredMode = Schema.RequiredMode.REQUIRED) @NotNull(message = "事件等级不能为空") private Integer eventLevel;
    @Schema(description = "时间窗口分钟") private Integer timeWindowMinutes;
    @Schema(description = "触发次数阈值") private Integer thresholdCount;
    @Schema(description = "静默去重分钟") private Integer silenceMinutes;
    @Schema(description = "是否微信推送 0否 1是") private Integer notifyWechat;
    @Schema(description = "是否短信兜底 0否 1是") private Integer notifySms;
    @Schema(description = "微信模板ID") private String templateId;
    @Schema(description = "详情跳转URL") private String detailUrl;
    @Schema(description = "备注") private String remark;
}
