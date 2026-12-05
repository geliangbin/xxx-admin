package com.nexloko.lkl.module.hotel.controller.app.alert.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;

@Schema(description = "B端 - 告警事件详情 Response VO")
@Data
public class AppAlertEventDetailRespVO {
    @Schema(description = "事件ID")
    private Long id;

    @Schema(description = "房间号")
    private String roomNo;

    @Schema(description = "是否绑定门锁")
    private Boolean hasMasterLock;

    @Schema(description = "电量")
    private String power;

    @Schema(description = "事件标题")
    private String eventTitle;
    
    @Schema(description = "简要说明（B端页面优先使用该字段）")
    private String eventBrief;

    @Schema(description = "兼容旧版小程序：返回与 eventBrief 相同的用户可读说明，不返回技术排查内容")
    private String eventContent;
    
    @Schema(description = "发生时间")
    private LocalDateTime eventTime;

    @Schema(description = "处理状态：0未处理 1已处理 2已忽略")
    private Integer status;

    @Schema(description = "推送状态：0未推送 1已推送 2推送失败")
    private Integer notifyStatus;
}