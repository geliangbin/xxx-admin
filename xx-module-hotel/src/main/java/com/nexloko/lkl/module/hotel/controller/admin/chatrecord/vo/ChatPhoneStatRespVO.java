package com.nexloko.lkl.module.hotel.controller.admin.chatrecord.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@Schema(description = "管理后台 - 聊天会话统计 Response VO")
public class ChatPhoneStatRespVO {

    @Schema(description = "门店ID", example = "1")
    private Long storeId;

    @Schema(description = "订单ID", example = "1001")
    private Long orderId;

    @Schema(description = "房间ID", example = "2001")
    private Long roomId;

    @Schema(description = "订单编号")
    private String orderCode;

    @Schema(description = "房间号")
    private String nickNum;

    @Schema(description = "最后一条消息内容")
    private String lastText;

    @Schema(description = "手机号", example = "13800138000")
    private String phone;

    @Schema(description = "消息总数", example = "12")
    private Integer totalMessageCount;

    @Schema(description = "未读数量", example = "3")
    private Integer unreadCount;

    @Schema(description = "未处理数量，和 unreadCount 保持同一业务口径，便于前端明确展示", example = "3")
    private Integer pendingCount;

    @Schema(description = "最后消息时间")
    private LocalDateTime lastMessageTime;

    @Schema(description = "昵称")
    private String nickName;

    @Schema(description = "用户名")
    private String userName;

    @Schema(description = "房间号")
    private String roomNo;


    @Schema(description = "最后消息内容")
    private String lastMessageText;

    @Schema(description = "最后消息状态（0=未读，1=已读，2=已拒绝）")
    private Integer lastMessageStatus;


    @Schema(description = "最后一条消息的聊天记录ID")
    private Long chatId;

    @Schema(description = "工单申请ID（续房/换房申请ID）")
    private Long requestId;

    @Schema(description = "工单类型（1=续住，2=清洁，3=换房，4=送物，5=开发票，6=退房）")
    private Integer applyType;

    @Schema(description = "最后一条消息的类型（0=文本聊天，1=工单，2=文件，3=图片）")
    private Integer messageType;


    @Schema(description = "工单状态（0=待处理, 1=已通过, 2=已拒绝, 3=已取消）")
    private Integer workOrderStatus;

    @Schema(description = "续住时间")
    private LocalDateTime extendStayTime;

    @Schema(description = "结束时间")
    private LocalDateTime endTime;

    @Schema(description = "工单备注")
    private String remark;

}