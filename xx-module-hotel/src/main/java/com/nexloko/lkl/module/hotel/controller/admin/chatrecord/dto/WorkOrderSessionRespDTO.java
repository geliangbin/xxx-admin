package com.nexloko.lkl.module.hotel.controller.admin.chatrecord.dto;

import lombok.Data;

import java.time.LocalDateTime;
import java.util.Date;

/**
 * 工单会话列表 DTO。
 */
@Data
public class WorkOrderSessionRespDTO {

    private String phone;

    private String subtitle;

    private LocalDateTime lastTime;

    private Integer unreadCount;

    private Long chatId;

    private Long requestId;

    private Long storeId;

    private Long orderId;

    private Integer extensionType;

    private String extensionTypeName;

    private Integer extensionStatus;

    private String extensionStatusName;

    private Long roomId;

    private String roomNo;

    private String roomName;

    private Long buildId;

    private String buildName;

    private Long floorId;

    private String floorName;

    private Integer floorNumber;

    private String roomLocationText;
}