package com.nexloko.lkl.module.hotel.enums.alert;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 告警等级：数字越大越严重。
 */
@Getter
@AllArgsConstructor
public enum AlertEventLevelEnum {
    INFO(1, "提醒"),
    WARNING(2, "预警"),
    DANGER(3, "严重");

    private final Integer level;
    private final String name;
}
