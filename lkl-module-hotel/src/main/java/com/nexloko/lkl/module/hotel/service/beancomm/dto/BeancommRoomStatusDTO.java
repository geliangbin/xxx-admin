package com.nexloko.lkl.module.hotel.service.beancomm.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;

import java.util.Map;

/**
 * /room/status 返回的单个设备状态。
 */
@Data
public class BeancommRoomStatusDTO {

    /** gateway / plug_card / temp_controller 等 */
    private String type;

    private String mac;

    @JsonProperty("dloc_id")
    private Integer dlocId;

    private Integer subtype;

    private Boolean online;

    /** 插卡取电时：on_off=on/off，plug_card=true/false */
    private Map<String, Object> status;
}
