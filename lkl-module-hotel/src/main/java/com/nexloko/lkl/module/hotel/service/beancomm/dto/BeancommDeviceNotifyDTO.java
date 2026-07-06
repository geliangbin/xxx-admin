package com.nexloko.lkl.module.hotel.service.beancomm.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;

import java.util.Map;

/**
 * 翼数设备状态 / 透传回包通知 DTO。
 *
 * <p>透传通知示例：</p>
 * <pre>
 * {
 *   "room_uuid": "00000000-0000-0000-000000000000",
 *   "device_name": "零火4键",
 *   "nick_name": "零火4键",
 *   "type": "zero_fire_switch",
 *   "mac": "dddddddddddd",
 *   "change": {
 *     "passthrough": "aabbccddeeff0011"
 *   }
 * }
 * </pre>
 *
 * <p>插卡取电状态通知示例：</p>
 * <pre>
 * {
 *   "room_uuid": "00000000-0000-0000-000000000000",
 *   "hotel_id": 25007,
 *   "room_no": "805",
 *   "device_name": "插卡取电",
 *   "nick_name": "插卡取电",
 *   "type": "plug_card",
 *   "mac": "f421aec03eae",
 *   "change": {
 *     "plug_card": {"previous": false, "current": true},
 *     "on_off": {"previous": "off", "current": "on"}
 *   }
 * }
 * </pre>
 */
@Data
public class BeancommDeviceNotifyDTO {

    /** 房间 UUID。 */
    @JsonProperty("room_uuid")
    private String roomUuid;

    /** 翼数酒店 ID。建议让对方推送时带上，便于定位门店。 */
    @JsonProperty("hotel_id")
    private Long hotelId;

    /** 房间号。建议让对方推送时带上，便于定位房间。 */
    @JsonProperty("room_no")
    private String roomNo;

    /** 设备名称，例如：插卡取电、零火4键。 */
    @JsonProperty("device_name")
    private String deviceName;

    /** 设备昵称。 */
    @JsonProperty("nick_name")
    private String nickName;

    /** 设备类型，例如 plug_card、zero_fire_switch、door_sensor。 */
    private String type;

    /** 设备 MAC。 */
    private String mac;

    /** 多路设备子序号，例如零火开关第几路。 */
    @JsonProperty("sub_index")
    private Integer subIndex;

    /**
     * 变化内容。
     *
     * <p>透传回包：change.passthrough</p>
     * <p>插卡取电状态：change.plug_card / change.on_off</p>
     */
    private Map<String, Object> change;
}
