package com.nexloko.lkl.module.hotel.controller.admin.chatrecord.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.List;

@Data
@Schema(description = "管理后台 - 批量/条件标记已读 Request VO")
public class ChatMarkReadReqVO {

    @Schema(description = "酒店ID（新参数）", example = "1")
    private Long storeId;


    @Schema(description = "单条消息ID", example = "1")
    private Long id;

    @Schema(description = "批量消息ID")
    private List<Long> ids;

    @Schema(description = "手机号", example = "13800138000")
    private String phone;

    @Schema(description = "订单ID", example = "1001")
    private Long orderId;

    @Schema(description = "房间ID", example = "2001")
    private Long roomId;

    @Schema(description = "工单ID", example = "3001")
    private Long requestId;

    public Long resolveStoreId() {
        return storeId != null ? storeId : storeId;
    }
}