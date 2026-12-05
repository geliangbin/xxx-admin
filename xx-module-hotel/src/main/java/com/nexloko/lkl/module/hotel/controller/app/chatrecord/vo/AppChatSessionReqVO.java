package com.nexloko.lkl.module.hotel.controller.app.chatrecord.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Data
@Schema(description = "企业端小程序 - 聊天会话查询 Request VO")
public class AppChatSessionReqVO {

    @Schema(description = "酒店ID（新参数）", example = "1")
    private Long storeId;


    @Schema(description = "订单ID", example = "1001")
    private Long orderId;

    @Schema(description = "房间ID", example = "2001")
    private Long roomId;

    @Schema(description = "工单ID", example = "3001")
    private Long requestId;

    @Schema(description = "手机号", example = "13800138000")
    private String phone;

    @Schema(description = "关键字", example = "138")
    private String keyword;

    @Schema(description = "消息类型（0=客户留言，1=工单）", example = "0")
    private Integer messageType;

    @Schema(description = "页码", example = "1")
    private Integer pageNo;

    @Schema(description = "每页数量", example = "10")
    private Integer pageSize;

    public Long resolvestoreId() {
        return storeId != null ? storeId : storeId;
    }
}