package com.nexloko.lkl.module.hotel.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public enum LockB1PhysicalActionEnum {

    OUTSIDE_OPEN("01", "OUTSIDE_OPEN", "外开门"),
    INSIDE_OPEN("02", "INSIDE_OPEN", "内开门"),
    KEY_OPEN("03", "KEY_OPEN", "钥匙开门"),
    DOOR_CLOSE_SUCCESS("04", "DOOR_CLOSE_SUCCESS", "关门成功"),
    ANTI_LOCK_OPEN("05", "ANTI_LOCK_OPEN", "反锁开启"),
    ANTI_LOCK_CLOSE("06", "ANTI_LOCK_CLOSE", "反锁关闭"),
    LATCH_OUT("07", "LATCH_OUT", "斜舌出"),
    LATCH_IN("08", "LATCH_IN", "斜舌进去"),
    LOW_POWER_40_ALARM("09", "LOW_POWER_40_ALARM", "低于40%电量报警"),
    LOW_POWER_20_ALARM("0A", "LOW_POWER_20_ALARM", "低于20%电量报警"),
    FAKE_LOCK_ALARM("0B", "FAKE_LOCK_ALARM", "假锁预警"),
    CLUTCH_DELAY_CLOSE("0C", "CLUTCH_DELAY_CLOSE", "离合延时暂时关闭"),
    CLUTCH_AUTO_CLOSE("0D", "CLUTCH_AUTO_CLOSE", "离合自动关闭"),
    CLUTCH_OPEN("0E", "CLUTCH_OPEN", "离合电机开启"),
    DOOR_MAGNET_OPEN("0F", "DOOR_MAGNET_OPEN", "门磁开关舌-开"),
    DOOR_MAGNET_CLOSE("10", "DOOR_MAGNET_CLOSE", "门磁开关舌-关"),
    NON_PHYSICAL_ACTION("FF", "NON_PHYSICAL_ACTION", "非物理动作"),
    UNKNOWN("XX", "UNKNOWN_PHYSICAL_ACTION", "未知物理动作");

    private final String code;
    private final String key;
    private final String name;

    public static LockB1PhysicalActionEnum getByCode(String code) {
        if (code == null) {
            return UNKNOWN;
        }
        for (LockB1PhysicalActionEnum item : values()) {
            if (item.code.equalsIgnoreCase(code)) {
                return item;
            }
        }
        return UNKNOWN;
    }
}