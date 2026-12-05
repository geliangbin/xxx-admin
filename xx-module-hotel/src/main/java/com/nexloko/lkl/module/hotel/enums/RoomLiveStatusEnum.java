package com.nexloko.lkl.module.hotel.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

import java.util.Objects;

@Getter
@AllArgsConstructor
public enum RoomLiveStatusEnum {

    UNKNOWN(0, "未知"),

    LIVING(1, "入住中"),

    EMPTY(2, "空房");

    private final Integer code;

    private final String desc;

    public static boolean isUnknown(Integer code) {
        return Objects.equals(UNKNOWN.code, code);
    }

    public static boolean isLiving(Integer code) {
        return Objects.equals(LIVING.code, code);
    }

    public static boolean isEmpty(Integer code) {
        return Objects.equals(EMPTY.code, code);
    }
}