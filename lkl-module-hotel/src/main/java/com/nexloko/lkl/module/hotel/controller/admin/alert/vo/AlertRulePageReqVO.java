package com.nexloko.lkl.module.hotel.controller.admin.alert.vo;

import com.nexloko.lkl.framework.common.pojo.PageParam;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import org.springframework.format.annotation.DateTimeFormat;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;
import java.time.LocalDateTime;

import static com.nexloko.lkl.framework.common.util.date.DateUtils.FORMAT_YEAR_MONTH_DAY_HOUR_MINUTE_SECOND;

@Schema(description = "管理后台 - 飞房/异常预警规则分页 Request VO")
@Data
public class AlertRulePageReqVO extends PageParam {
    @Schema(description = "门店ID") private Long storeId;
    @Schema(description = "规则名称") private String ruleName;
    @Schema(description = "事件类型") private String eventType;
    @Schema(description = "启用状态 0禁用 1启用") private Integer enableStatus;
    @Schema(description = "事件等级 1提醒 2预警 3严重") private Integer eventLevel;
    @DateTimeFormat(pattern = FORMAT_YEAR_MONTH_DAY_HOUR_MINUTE_SECOND)
    @Schema(description = "创建时间") private LocalDateTime[] createTime;
}
