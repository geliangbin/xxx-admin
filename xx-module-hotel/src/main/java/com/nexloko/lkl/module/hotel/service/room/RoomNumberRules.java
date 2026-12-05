package com.nexloko.lkl.module.hotel.service.room;

/** 房间号是由 ASCII 0-9 构成的业务字符串，保留前导零。 */
public final class RoomNumberRules {
    private RoomNumberRules() { }

    public static boolean isDigitsOnly(String value) {
        return value != null && !value.isEmpty() && value.matches("[0-9]+");
    }

    public static boolean isOptionalDigitsOnly(String value) {
        return value == null || value.isEmpty() || isDigitsOnly(value);
    }
}
