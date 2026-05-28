package com.nexloko.lkl.module.hotel.controller.admin.liveorder.bo;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 退房查询上下文 BO
 *
 * 用于 MPJ 联查入住单 + 房间信息
 */
@Data
public class LiveOrderCheckoutBO {

    /**
     * 入住单ID
     */
    private Long orderId;

    /**
     * 订单编码
     */
    private String code;

    /**
     * 门店ID
     */
    private Long storeId;

    /**
     * 房间ID
     */
    private Long roomId;

    /**
     * 入住状态：0未知 1入住中 2已退房
     */
    private Integer status;

    /**
     * 入住时间
     */
    private LocalDateTime liveInAt;

    /**
     * 退房时间
     */
    private LocalDateTime liveOutAt;

    /**
     * 原订单ID
     */
    private Long originalOrderId;

    /**
     * 是否被换房替代：0否 1是
     */
    private Integer isReplaced;

    /**
     * 房间名称
     */
    private String roomName;

    /**
     * 房间号
     */
    private String nickNum;

    /**
     * 房间启停状态
     */
    private String roomStatus;

    /**
     * 清洁状态
     */
    private String cleanState;

    /**
     * 房态（可选）
     * 1=在住 2=空房
     */
    private Integer liveStatus;

    /**
     * 房间设备ID
     */
    private String deviceId;
}