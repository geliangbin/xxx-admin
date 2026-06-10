package com.nexloko.lkl.module.hotel.service.beancomm.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;

import java.util.List;

/**
 * /room/info 返回的设备信息。
 */
@Data
public class BeancommDeviceDTO {

    @JsonProperty("device_name")
    private String deviceName;

    @JsonProperty("nick_name")
    private String nickName;

    /** gateway / zero_fire_switch / plug_card / temp_controller 等 */
    private String type;

    @JsonProperty("switch_num")
    private Integer switchNum;

    private String mac;

    @JsonProperty("dloc_id")
    private Integer dlocId;

    private Integer naddr;

    @JsonProperty("sub_device")
    private List<Object> subDevice;
}
