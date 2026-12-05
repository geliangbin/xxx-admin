package com.nexloko.lkl.module.hotel.controller.app.chatrecord.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Schema(description = "企业小程序 - 未读消息数量统计 Response VO")
@Data
public class UnreadCountRespVO {

    @Schema(description = "客流未读数", required = true, example = "5")
    private Integer chatUnread;

    @Schema(description = "工单未读数", required = true, example = "3")
    private Integer workOrderUnread;

    @Schema(description = "总未读数", required = true, example = "8")
    private Integer total;

}