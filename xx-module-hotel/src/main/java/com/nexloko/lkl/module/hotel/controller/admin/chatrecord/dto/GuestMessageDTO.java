package com.nexloko.lkl.module.hotel.controller.admin.chatrecord.dto;


import lombok.Data;

@Data
public class GuestMessageDTO {


    private  Long id;
    private Long storeId;      // 酒店ID（即 storeId）
    private String phone;      // 客人手机号
    private String text;       // 消息内容
    private Integer messageType ; // 0=文本（可扩展）
    private Long requestId;
    private Long orderId;

}
