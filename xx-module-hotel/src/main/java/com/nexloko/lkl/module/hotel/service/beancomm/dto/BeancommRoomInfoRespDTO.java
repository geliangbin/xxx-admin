package com.nexloko.lkl.module.hotel.service.beancomm.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;

import java.util.List;

/**
 * /room/info 返回数据。
 */
@Data
public class BeancommRoomInfoRespDTO {

    @JsonProperty("room_no")
    private String roomNo;

    @JsonProperty("device_list")
    private List<BeancommDeviceDTO> deviceList;

    @JsonProperty("scene_list")
    private List<Object> sceneList;
}
