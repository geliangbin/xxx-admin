package com.nexloko.lkl.module.hotel.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public enum LockB1OperationEnum {

    CUSTOMER_CARD_SWIPE("10", "CUSTOMER_CARD_SWIPE", "客户卡刷卡"),
    OTHER_CARD_SWIPE("11", "OTHER_CARD_SWIPE", "其他卡刷卡"),
    FLOOR_CARD_SWIPE("12", "FLOOR_CARD_SWIPE", "楼层卡刷卡"),
    BUILDING_CARD_SWIPE("13", "BUILDING_CARD_SWIPE", "楼栋卡刷卡"),
    ID_CARD_SWIPE("14", "ID_CARD_SWIPE", "身份证刷卡"),
    BLUETOOTH_UNLOCK("15", "BLUETOOTH_UNLOCK", "蓝牙开锁"),
    PASSWORD_UNLOCK("16", "PASSWORD_UNLOCK", "密码按键开锁"),
    QRCODE_UNLOCK("17", "QRCODE_UNLOCK", "扫码开锁"),
    DRY_CONTACT_UNLOCK("18", "DRY_CONTACT_UNLOCK", "干接点开锁"),
    TEST_A_CARD("19", "TEST_A_CARD", "测试A卡"),
    TEST_B_CARD_UNLOCK("1A", "TEST_B_CARD_UNLOCK", "测试B卡开锁"),
    OFFLINE_CARD_UNLOCK("1B", "OFFLINE_CARD_UNLOCK", "离线制卡开锁"),
    PHYSICAL_ACTION("FF", "PHYSICAL_ACTION", "物理动作"),
    UNKNOWN("XX", "UNKNOWN_OPERATION", "未知操作模式");

    private final String code;
    private final String key;
    private final String name;

    public static LockB1OperationEnum getByCode(String code) {
        if (code == null) {
            return UNKNOWN;
        }
        for (LockB1OperationEnum item : values()) {
            if (item.code.equalsIgnoreCase(code)) {
                return item;
            }
        }
        return UNKNOWN;
    }
}