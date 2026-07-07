package com.nexloko.lkl.module.hotel.constant;

/**
 * 酒店制卡记录状态常量
 *
 * 状态说明：
 * 0 = 已过期
 * 1 = 生效中
 * 2 = 已重制
 * 3 = 已失效
 * 4 = 制卡失败
 * 5 = 待写卡确认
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

    /**
     * 制卡失败
     *
     * <p>用于后端已生成写卡指令，但是本地发卡器真实写卡失败的场景。</p>
     */
    public static final Integer FAILED = 4;

    /**
     * 待写卡确认
     *
     * <p>后端只生成了写卡指令，尚未收到前端/本地发卡器写卡成功结果。</p>
     */
    public static final Integer PENDING_WRITE = 5;

}