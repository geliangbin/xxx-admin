package com.nexloko.lkl.module.hotel.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public enum LockTypeEnum {

    PASSWORD_LOCK(1, "密码锁"),

    QRCODE_LOCK(2, "二维码锁"),

    UNKNOWN(99, "未知");


    private final Integer type;

    private final String name;

    public static LockTypeEnum ofType(Integer type) {
        if (type == null) {
            return UNKNOWN;
        }
        for (LockTypeEnum item : values()) {
            if (item.type.equals(type)) {
                return item;
            }
        }
        return UNKNOWN;
    }
}