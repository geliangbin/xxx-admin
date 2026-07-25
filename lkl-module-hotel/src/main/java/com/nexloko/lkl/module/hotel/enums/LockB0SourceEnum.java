package com.nexloko.lkl.module.hotel.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public enum LockB0SourceEnum {

    BLUETOOTH("C0", "手机蓝牙"),
    MAKE_CARD("C1", "制作房卡"),
    FLOOR_CARD("C2", "楼层卡"),
    BUILDING_CARD("C3", "楼栋卡"),
    ALL_PASS_CARD("C4", "通卡"),
    M1_CARD("C5", "M1卡ID凭证设置"),
    ID_CARD("C6", "身份证ID设置"),
    PASSWORD("C7", "专属密码凭证设置"),
    QRCODE("C8", "二维码凭证"),
    REMOTE("C9", "RCU远程"),
    SUITE_CARD("CA", "套房卡"),
    OFFLINE_CARD("CB", "离线制客房卡"),
    MULTI_CARD("CC", "多卡开门"),
    TEMP_CARD("CD", "临时制卡"),
    UNKNOWN("XX", "未知来源");

    private final String code;
    private final String name;

    public static LockB0SourceEnum getByCode(String code) {
        if (code == null) {
            return UNKNOWN;
        }
        for (LockB0SourceEnum item : values()) {
            if (item.code.equalsIgnoreCase(code)) {
                return item;
            }
        }
        return UNKNOWN;
    }
}