package com.nexloko.lkl.module.hotel.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public enum LockA1FunctionEnum {

    TEST_MODE("01", "A1_TEST_MODE", "进入测试模式"),
    CLOUD_UPGRADE("02", "A1_CLOUD_UPGRADE", "进入云升级模式"),
    UPGRADE_BANK1("03", "A1_UPGRADE_BANK1", "升级bank1区代码"),
    RESTART_TOUCH("04", "A1_RESTART_TOUCH", "重启触摸芯片"),
    VOICE_ON("05", "A1_VOICE_ON", "开启语音"),
    VOICE_OFF("06", "A1_VOICE_OFF", "关闭语音"),
    KEY_ON("07", "A1_KEY_ON", "开启按键功能"),
    KEY_OFF("08", "A1_KEY_OFF", "关闭按键功能"),
    NORMALLY_OPEN("09", "A1_NORMALLY_OPEN", "常开模式"),
    FACTORY_RESET_KEEP_LOG("0A", "A1_FACTORY_RESET_KEEP_LOG", "恢复出厂设置（保留历史记录）"),
    CLEAR_LOCK_LOG("0B", "A1_CLEAR_LOCK_LOG", "清除门锁日志"),
    RESTART_DEVICE("0C", "A1_RESTART_DEVICE", "重启设备"),
    BLE_UPGRADE("0D", "A1_BLE_UPGRADE", "进入蓝牙升级模式"),
    FORCE_FACTORY_RESET("0E", "A1_FORCE_FACTORY_RESET", "强制恢复出厂设置"),
    UNKNOWN("XX", "A1_UNKNOWN", "未知A1功能模式");

    private final String code;
    private final String key;
    private final String name;

    public static LockA1FunctionEnum getByCode(String code) {
        if (code == null) {
            return UNKNOWN;
        }
        for (LockA1FunctionEnum item : values()) {
            if (item.code.equalsIgnoreCase(code)) {
                return item;
            }
        }
        return UNKNOWN;
    }
}