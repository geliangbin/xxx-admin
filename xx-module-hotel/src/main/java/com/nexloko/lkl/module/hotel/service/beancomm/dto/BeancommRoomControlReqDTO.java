package com.nexloko.lkl.module.hotel.service.beancomm.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;

import java.util.Map;

/**
 * /room/control 请求参数。
 */
@Data
public class BeancommRoomControlReqDTO {

    @JsonProperty("room_uuid")
    private String roomUuid;

    @JsonProperty("hotel_id")
    private Long hotelId;

    @JsonProperty("room_no")
    private String roomNo;

    /** 例如：turn_on / turn_off / execute_scene */
    private String action;

    /** 设备 MAC；插卡取电设备传 plug_card 设备的 mac */
    private String mac;

    /** 扩展参数；插卡取电通常传空对象即可 */
    private Map<String, Object> payload;
}
