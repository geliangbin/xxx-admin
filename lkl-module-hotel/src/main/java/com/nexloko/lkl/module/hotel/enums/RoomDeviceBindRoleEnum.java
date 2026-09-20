package com.nexloko.lkl.module.hotel.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public enum RoomDeviceBindRoleEnum {

    MASTER_LOCK("MASTER_LOCK", "主门锁", 1),

    POWER_SWITCH("POWER_SWITCH", "取电开关", 4),

    GATEWAY("GATEWAY", "网关", 7),

    ACCESS_CONTROL("ACCESS_CONTROL", "门禁", 9),

    ELEVATOR("ELEVATOR", "梯禁", 8),

    BLE_485("BLE_485", "蓝牙485模块", 5),

    DRY_CONTACT("DRY_CONTACT", "干接点模块", 2),

    DOOR_LOCK_MODULE("DOOR_LOCK_MODULE", "门锁模块", 3),

    OTHER("OTHER", "其他", 99);

    private final String role;

    private final String name;

    private final Integer deviceType;

    public static RoomDeviceBindRoleEnum ofRole(String role) {
        if (role == null || role.trim().isEmpty()) {
            return null;
        }
        for (RoomDeviceBindRoleEnum item : values()) {
            if (item.role.equalsIgnoreCase(role.trim())) {
                return item;
            }
        }
        return null;
    }

    public static boolean isMasterLock(String role) {
        return MASTER_LOCK.role.equalsIgnoreCase(role);
    }

    public static RoomDeviceBindRoleEnum ofDeviceType(Integer deviceType) {
        if (deviceType == null) {
            return null;
        }
        for (RoomDeviceBindRoleEnum item : values()) {
            if (item.deviceType.equals(deviceType)) {
                return item;
            }
        }
        return null;
    }
}