package com.nexloko.lkl.module.hotel.service.beancomm.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;

/**
 * 翼数开放平台房间定位参数。
 * room_uuid 与 hotel_id + room_no 二选一。
 */
@Data
public class BeancommRoomLocateReqDTO {

    @JsonProperty("room_uuid")
    private String roomUuid;

    @JsonProperty("hotel_id")
    private Long hotelId;

    @JsonProperty("room_no")
    private String roomNo;
}
