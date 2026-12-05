package com.nexloko.lkl.module.hotel.controller.app.alert.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Schema(description = "B端 - 告警事件汇总 Response VO")
@Data
public class AppAlertEventSummaryRespVO {
    @Schema(description = "事件类型")
    private String eventType;
    
    @Schema(description = "事件标题")
    private String eventTitle;
    
    @Schema(description = "总条数")
    private Integer totalCount;
    
    @Schema(description = "已处理数")
    private Integer handledCount;
    
    @Schema(description = "未处理数")
    private Integer unhandledCount;
}