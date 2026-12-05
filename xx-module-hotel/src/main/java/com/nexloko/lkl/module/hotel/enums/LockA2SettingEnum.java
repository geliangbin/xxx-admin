package com.nexloko.lkl.module.hotel.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public enum LockA2SettingEnum {

    SET_CARD_SECTOR("01", "A2_SET_CARD_SECTOR", "设置卡扇区"),
    SET_SECTOR_PASSWORD("02", "A2_SET_SECTOR_PASSWORD", "设置卡扇区密码"),
    SET_PAIR_MAC("03", "A2_SET_PAIR_MAC", "设置接收配对设备MAC"),
    SET_CREDENTIAL("04", "A2_SET_CREDENTIAL", "设置卡凭证"),
    DELETE_CREDENTIAL("05", "A2_DELETE_CREDENTIAL", "删除卡凭证"),
    SET_BUILDING_FLOOR("06", "A2_SET_BUILDING_FLOOR", "设置楼栋楼层标识"),
    SET_SUITE("07", "A2_SET_SUITE", "设置套房标识"),
    UPLOAD_HISTORY("08", "A2_UPLOAD_HISTORY", "上传门锁历史记录"),
    SET_HOTEL_ID("09", "A2_SET_HOTEL_ID", "设置酒店ID"),
    SET_CUSTOMER_BASE_ID("0A", "A2_SET_CUSTOMER_BASE_ID", "设置客户卡基准ID"),
    SET_BUILDING_PASS_BASE_ID("0B", "A2_SET_BUILDING_PASS_BASE_ID", "设置楼栋/通卡基准ID"),
    UPLOAD_CONFIG("0C", "A2_UPLOAD_CONFIG", "上传对应配置信息"),
    UPLOAD_CREDENTIAL("0D", "A2_UPLOAD_CREDENTIAL", "上传凭证值"),
    SET_FLOOR_BASE_ID("0E", "A2_SET_FLOOR_BASE_ID", "设置楼层卡基准ID"),
    SET_BROADCAST_INTERVAL("0F", "A2_SET_BROADCAST_INTERVAL", "设置广播时间间隔"),
    SET_ROOM_GROUP("10", "A2_SET_ROOM_GROUP", "设置房号分组信息"),
    UNKNOWN("XX", "A2_UNKNOWN", "未知A2设置模式");

    private final String code;
    private final String key;
    private final String name;

    public static LockA2SettingEnum getByCode(String code) {
        if (code == null) {
            return UNKNOWN;
        }
        for (LockA2SettingEnum item : values()) {
            if (item.code.equalsIgnoreCase(code)) {
                return item;
            }
        }
        return UNKNOWN;
    }
}