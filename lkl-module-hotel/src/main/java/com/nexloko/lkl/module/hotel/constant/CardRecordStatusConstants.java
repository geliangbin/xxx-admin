package com.nexloko.lkl.module.hotel.constant;

/**
 * 酒店制卡记录状态常量
 *
 * 状态说明：
 * 0 = 已过期
 * 1 = 生效中
 * 2 = 已重制
 * 3 = 已失效
 */
public final class CardRecordStatusConstants {

    private CardRecordStatusConstants() {
    }

    /**
     * 已过期
     */
    public static final Integer EXPIRED = 0;

    /**
     * 生效中
     */
    public static final Integer EFFECTIVE = 1;

    /**
     * 已重制
     */
    public static final Integer REWRITTEN = 2;

    /**
     * 已失效
     */
    public static final Integer INVALID = 3;

}