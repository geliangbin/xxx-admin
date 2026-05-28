package com.nexloko.lkl.module.hotel.controller.admin.room.vo;

import lombok.Data;

@Data
public class GuestCountByOrderRespVO {

    /**
     * 订单ID
     */
    private Long orderId;

    /**
     * 入住人数
     */
    private Long cnt;
}