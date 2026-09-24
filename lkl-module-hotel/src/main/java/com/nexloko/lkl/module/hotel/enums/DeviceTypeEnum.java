package com.nexloko.lkl.module.hotel.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

import java.util.Arrays;
import java.util.List;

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

    /**
     * 获取设备类型字符串（用于数据库查询）
     * @return MASTER_LOCK / POWER_SWITCH / GETEWAY
     */
    public String getTypeStr() {
        switch (this) {
            case DOOR_LOCK:
                return "MASTER_LOCK";
            case POWER_SWITCH:
                return "POWER_SWITCH";
            case GATEWAY:
                return "GATEWAY";
            default:
                return "MASTER_LOCK";
        }
    }

    /**
     * 根据设备类型和子类型获取 hardware_version 列表
     * @param subType 子类型：BLE 或 WIFI
     * @return hardware_version 列表，如果不需要转换则返回 null
     *
     */
    public List<String> getHardwareVersions(String subType) {
        String subTypeUpper = subType != null ? subType.toUpperCase() : null;

        if (this == GATEWAY && "BLE".equals(subTypeUpper)) {
            return Arrays.asList("51");
        } else if (this == GATEWAY && "WIFI".equals(subTypeUpper)) {
            return Arrays.asList("50");
        } else if (this == POWER_SWITCH && "WIFI".equals(subTypeUpper)) {
            return Arrays.asList("10");
        } else if (this == POWER_SWITCH && "BLE".equals(subTypeUpper)) {
            return Arrays.asList("11", "12");
        } else if (this == DRY_CONTACT) {
            return Arrays.asList("05");
        } else if (this == DOOR_LOCK_MODULE) {
            return Arrays.asList("06");
        } else if (this == BLE_485) {
            return Arrays.asList("20");
        } else if (this == ELEVATOR) {
            return Arrays.asList("70");
        } else if (this == ACCESS_CONTROL) {
            return Arrays.asList("80");
        }
        return null;
    }
}