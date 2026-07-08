package com.nexloko.lkl.module.hotel.controller.app.chatrecord.vo;

import com.nexloko.lkl.framework.common.pojo.PageParam;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Data
@Schema(description = "企业端小程序 - 聊天消息分页查询 Request VO")
public class ChatMessagePageReqVO extends PageParam {

    @Schema(description = "页码（新参数）", example = "1")
    private Integer pageNo;

    @Schema(description = "页码（旧参数，兼容）", example = "1")
    private Integer pageNum;

    @Schema(description = "分页大小", example = "10")
    private Integer pageSize;

    @Schema(description = "酒店ID（新参数）", example = "1")
    private Long StoreId;

    @Schema(description = "酒店ID（旧参数，兼容）", example = "1")
    private Long storeId;

    @Schema(description = "订单ID", example = "1001")
    private Long orderId;

    @Schema(description = "房间ID", example = "2001")
    private Long roomId;

    @Schema(description = "工单ID", example = "3001")
    private Long requestId;

    @Schema(description = "手机号", example = "13800138000")
    private String phone;

    public Long resolveStoreId() {
        return StoreId != null ? StoreId : storeId;
    }

}