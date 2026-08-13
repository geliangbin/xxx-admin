package com.nexloko.lkl.module.openapi.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public enum CardTypeEnum {

    ROOM(0, "房卡", "普通卡"),
    BUILDING(1, "楼栋卡", "楼栋卡"),
    FLOOR(2, "楼层卡", "楼层卡"),
    ALL_ACCESS(3, "全通卡", "全通卡");

    private final Integer code;
    private final String name;
    private final String writeCardType;

    public static CardTypeEnum fromCode(Integer code) {
        for (CardTypeEnum type : values()) {
            if (type.getCode().equals(code)) {
                return type;
            }
        }
        throw new IllegalArgumentException("未知的卡类型: " + code);
    }

    public static String getWriteCardType(Integer code) {
        return fromCode(code).getWriteCardType();
    }
}