package com.nexloko.lkl.module.hotel.controller.app.alert.vo;

import com.nexloko.lkl.framework.common.pojo.PageParam;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import org.springframework.format.annotation.DateTimeFormat;

import javax.validation.constraints.NotNull;
import java.time.LocalDateTime;

import static com.nexloko.lkl.framework.common.util.date.DateUtils.FORMAT_YEAR_MONTH_DAY_HOUR_MINUTE_SECOND;

@Schema(description = "B端 - 告警事件详情分页 Request VO")
@Data
public class AppAlertEventDetailReqVO extends PageParam {
    @NotNull(message = "门店ID不能为空")
    private Long storeId;
    
    @Schema(description = "事件类型（为空表示查询全部）")
    private String eventType;
    
    @Schema(description = "处理状态")
    private Integer status;
    
    @DateTimeFormat(pattern = FORMAT_YEAR_MONTH_DAY_HOUR_MINUTE_SECOND)
    private LocalDateTime[] eventTime;
}