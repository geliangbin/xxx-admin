package com.nexloko.lkl.module.hotel.controller.admin.room.vo;

import lombok.Data;

@Data
public class CardRecordCountByOrderRespVO {

    /**
     * 订单ID
     */
    private Long orderId;

    /**
     * 数量
     */
    private Long cnt;
}