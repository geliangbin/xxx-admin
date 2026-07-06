package com.nexloko.lkl.module.hotel.enums.log;

import cn.hutool.core.util.StrUtil;

/**
 * 门锁日志平台来源常量。
 *
 * <p>说明：</p>
 * <ul>
 *     <li>type 仍然保留原语义：1=下发/后台生成，2=设备回调/上报。</li>
 *     <li>platform_source 专门表示日志来自哪个平台链路，避免把 C 端蓝牙、RCU网关、工厂测试混在一起。</li>
 *     <li>log_scene 用于兼容 profileapi 已经上报的 C_CLIENT / FACTORY_TEST 场景。</li>
 * </ul>
 */
public final class LockLogPlatformConstants {

    private LockLogPlatformConstants() {
    }

    /** C 端小程序 / profileapi 蓝牙链路。 */
    public static final String PLATFORM_C_CLIENT = "C_CLIENT";

    /** 工厂测试 / 锁具测试链路。 */
    public static final String PLATFORM_FACTORY_TEST = "FACTORY_TEST";

    /** RCU网关 / Beancomm 网关链路。 */
    public static final String PLATFORM_BEANCOMM = "BEANCOMM";

    /** 老数据或无法判断来源。 */
    public static final String PLATFORM_UNKNOWN = "UNKNOWN";

    public static final String LOG_SCENE_C_CLIENT = "C_CLIENT";
    public static final String LOG_SCENE_FACTORY_TEST = "FACTORY_TEST";

    public static String normalizePlatformSource(String platformSource,
                                                 String logScene,
                                                 String cmd,
                                                 String source,
                                                 String description) {
        String value = StrUtil.trimToNull(platformSource);
        if (StrUtil.isNotBlank(value)) {
            return value.toUpperCase();
        }

        String scene = StrUtil.trimToNull(logScene);
        if (StrUtil.equalsIgnoreCase(scene, LOG_SCENE_FACTORY_TEST)) {
            return PLATFORM_FACTORY_TEST;
        }
        if (StrUtil.equalsIgnoreCase(scene, LOG_SCENE_C_CLIENT)) {
            return PLATFORM_C_CLIENT;
        }

        String text = StrUtil.nullToEmpty(cmd) + " " + StrUtil.nullToEmpty(source) + " " + StrUtil.nullToEmpty(description);
        String lowerText = text.toLowerCase();
        if (lowerText.contains("beancomm") || text.contains("翼数") || text.contains("RCU") || StrUtil.startWithIgnoreCase(cmd, "B4") || StrUtil.startWithIgnoreCase(cmd, "B5")) {
            return PLATFORM_BEANCOMM;
        }
        if (text.contains("蓝牙") || text.contains("小程序") || lowerText.contains("profile")) {
            return PLATFORM_C_CLIENT;
        }
        return PLATFORM_UNKNOWN;
    }

    public static String getPlatformSourceName(String platformSource) {
        if (StrUtil.equalsIgnoreCase(platformSource, PLATFORM_BEANCOMM)) {
            return "RCU网关";
        }
        if (StrUtil.equalsIgnoreCase(platformSource, PLATFORM_C_CLIENT)) {
            return "C端小程序";
        }
        if (StrUtil.equalsIgnoreCase(platformSource, PLATFORM_FACTORY_TEST)) {
            return "工厂测试";
        }
        return "未知来源";
    }
}
