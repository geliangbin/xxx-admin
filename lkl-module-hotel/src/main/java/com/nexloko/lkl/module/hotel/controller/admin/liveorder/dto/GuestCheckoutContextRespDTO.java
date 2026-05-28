package com.nexloko.lkl.module.hotel.controller.admin.liveorder.dto;

import lombok.Data;

import java.util.Date;

/**
 * 客人离店上下文
 */
@Data
public class GuestCheckoutContextRespDTO {

    /**
     * 客人ID
     */
    private Long guestId;

    /**
     * 客人姓名
     */
    private String guestName;

    /**
     * 入住单ID
     */
    private Long orderId;

    /**
     * 房间ID
     */
    private Long roomId;

    /**
     * 客人状态：0未到 1已入住 2已离店
     */
    private Integer guestStatus;

    /**
     * 入住单状态：0未知 1入住中 2已退房
     */
    private Long orderStatus;

    /**
     * 入住单原退房时间（计划退房时间）
     */
    private Date orderLiveOutAt;


    /**
     * 酒店Id
     */
    private Long storeId;
}