package com.nexloko.lkl.module.hotel.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public enum DeviceTypeEnum {

    DOOR_LOCK(1, "门锁"),

    DRY_CONTACT(2, "干接点模块"),

    DOOR_LOCK_MODULE(3, "门锁模块"),

    POWER_SWITCH(4, "取电开关"),

    BLE_485(5, "蓝牙485模块"),

    CARD_READER(6, "发卡器"),

    GATEWAY(7, "网关"),

    ELEVATOR(8, "梯禁"),

    ACCESS_CONTROL(9, "门禁"),

    UNKNOWN(99, "未知");

    private final Integer type;

    private final String name;

    public static DeviceTypeEnum ofType(Integer type) {
        if (type == null) {
            return UNKNOWN;
        }
        for (DeviceTypeEnum item : values()) {
            if (item.type.equals(type)) {
                return item;
            }
        }
        return UNKNOWN;
    }

    public static boolean isDoorLock(Integer type) {
        return DOOR_LOCK.type.equals(type);
    }
}