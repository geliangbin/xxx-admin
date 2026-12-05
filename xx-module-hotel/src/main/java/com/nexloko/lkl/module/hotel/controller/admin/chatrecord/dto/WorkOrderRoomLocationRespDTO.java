package com.nexloko.lkl.module.hotel.controller.admin.chatrecord.dto;

import lombok.Data;

import java.time.LocalDateTime;
import java.util.Date;

/**
 * 工单房间位置 DTO。
 */
@Data
public class WorkOrderRoomLocationRespDTO {

    private Long chatId;

    private Long requestId;

    private Long storeId;

    private Long orderId;

    private String phone;

    private String text;

    private Integer chatType;

    private Integer chatStatus;

    private Integer messageType;

    private LocalDateTime chatCreateTime;

    private Long extensionId;

    private Integer extensionType;

    private String extensionTypeName;

    private Integer extensionStatus;

    private String extensionStatusName;

    private Long roomId;

    private String roomNo;

    private String roomName;

    private String roomNum;

    private Long buildId;

    private String buildName;

    private String buildCode;

    private Long floorId;

    private String floorName;

    private Integer floorNumber;

    private String roomLocationText;
}