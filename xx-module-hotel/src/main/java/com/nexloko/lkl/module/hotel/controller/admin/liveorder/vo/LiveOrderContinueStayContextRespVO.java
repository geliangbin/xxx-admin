package com.nexloko.lkl.module.hotel.controller.admin.liveorder.vo;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 续住上下文信息（内部联表查询结果）
 */
@Data
public class LiveOrderContinueStayContextRespVO {

    // ---------- 入住单 ----------
    private Long orderId;
    private Long storeId;
    private Long roomId;
    private Integer orderStatus;
    private LocalDateTime liveOutAt;
    private String delFlag;

    // ---------- 续房工单 ----------
    private Long workOrderId;
    private Long workOrderOrderId;
    private Long workOrderRoomId;
    private Integer workOrderStatus;
    private String submitPhone;

    // ---------- 聊天记录 ----------
    private Long chatId;
    private Long chatOrderId;
    private Long chatRequestId;
    private Integer chatStatus;

    private String phone;
}