package com.nexloko.lkl.module.hotel.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public enum LockA4FunctionEnum {

    BLE_EMERGENCY("01", "A4_BLE_EMERGENCY", "蓝牙应急权限开锁"),
    BLE_NORMAL("02", "A4_BLE_NORMAL", "蓝牙普通权限开锁"),
    CUSTOMER_CARD_EMERGENCY("03", "A4_CUSTOMER_CARD_EMERGENCY", "客户卡单开应急权限"),
    CUSTOMER_CARD_NORMAL("04", "A4_CUSTOMER_CARD_NORMAL", "客户卡单开普通权限"),
    FLOOR_NORMAL("05", "A4_FLOOR_NORMAL", "楼层普通权限开锁"),
    FLOOR_EMERGENCY("06", "A4_FLOOR_EMERGENCY", "楼层应急权限开锁"),
    BUILDING_NORMAL("07", "A4_BUILDING_NORMAL", "楼栋普通权限开锁"),
    BUILDING_EMERGENCY("08", "A4_BUILDING_EMERGENCY", "楼栋应急权限开锁"),
    ALL_PASS_EMERGENCY("09", "A4_ALL_PASS_EMERGENCY", "全通应急权限开锁"),
    ALL_PASS_NORMAL("0A", "A4_ALL_PASS_NORMAL", "全通普通权限开锁"),
    SUITE_NORMAL("0B", "A4_SUITE_NORMAL", "套房普通权限开锁"),
    SUITE_EMERGENCY("0C", "A4_SUITE_EMERGENCY", "套房应急权限开锁"),
    DRY_CONTACT_NORMAL("0D", "A4_DRY_CONTACT_NORMAL", "干接点普通权限开锁"),
    DRY_CONTACT_EMERGENCY("0E", "A4_DRY_CONTACT_EMERGENCY", "干接点应急权限开锁"),
    UNKNOWN("XX", "A4_UNKNOWN", "未知A4开锁模式");

    private final String code;
    private final String key;
    private final String name;

    public static LockA4FunctionEnum getByCode(String code) {
        if (code == null) {
            return UNKNOWN;
        }
        for (LockA4FunctionEnum item : values()) {
            if (item.code.equalsIgnoreCase(code)) {
                return item;
            }
        }
        return UNKNOWN;
    }
}