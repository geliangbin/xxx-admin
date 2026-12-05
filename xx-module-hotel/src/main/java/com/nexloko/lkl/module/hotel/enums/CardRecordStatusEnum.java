package com.nexloko.lkl.module.hotel.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 房卡记录状态枚举
 *
 * h_card_record.status:
 * 0 = 已过期
 * 1 = 生效中
 * 2 = 已重制
 * 3 = 已失效
 * 4 = 制卡失败
 * 5 = 待写卡确认
 */
@Getter
@AllArgsConstructor
public enum CardRecordStatusEnum {

    EXPIRED(0, "已过期"),

    EFFECTIVE(1, "生效中"),

    REWRITTEN(2, "已重制"),

    INVALID(3, "已失效"),

    FAILED(4, "制卡失败"),

    PENDING_WRITE(5, "待写卡确认");

    private final Integer status;

    private final String name;

}