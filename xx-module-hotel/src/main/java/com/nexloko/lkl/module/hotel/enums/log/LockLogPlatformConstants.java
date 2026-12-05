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

    /** B 端小程序链路。 */
    public static final String PLATFORM_B_CLIENT = "B_CLIENT";

    /** 工厂测试 / 锁具测试链路。 */
    public static final String PLATFORM_FACTORY_TEST = "FACTORY_TEST";

    /** RCU网关 / Beancomm 网关上报链路，主要用于 B4/B5 网关回包和旧数据。 */
    public static final String PLATFORM_BEANCOMM = "BEANCOMM";

    /** C端小程序通过 RCU 兜底远程下发。 */
    public static final String PLATFORM_C_CLIENT_RCU = "C_CLIENT_RCU";

    /** 管理后台通过 RCU 主动下发。 */
    public static final String PLATFORM_ADMIN_RCU = "ADMIN_RCU";

    /** 第三方 OpenAPI 链路。 */
    public static final String PLATFORM_OPEN_API = "OPEN_API";

    /** 老数据或无法判断来源。 */
    public static final String PLATFORM_UNKNOWN = "UNKNOWN";

    /** NexLoko self-developed gateway BLE passthrough, separate from Beancomm/RCU. */
    public static final String PLATFORM_NEXLOKO_SELF_GATEWAY = "NEXLOKO_SELF_GATEWAY";

    public static final String LOG_SCENE_C_CLIENT = "C_CLIENT";
    public static final String LOG_SCENE_B_CLIENT = "B_CLIENT";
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
        String text = StrUtil.nullToEmpty(cmd) + " " + StrUtil.nullToEmpty(source) + " " + StrUtil.nullToEmpty(description);
        String lowerText = text.toLowerCase();
        if (StrUtil.equalsIgnoreCase(scene, LOG_SCENE_B_CLIENT)
                || text.contains("B端小程序") || lowerText.contains("b_client")) {
            return PLATFORM_B_CLIENT;
        }
        if (StrUtil.equalsIgnoreCase(scene, LOG_SCENE_C_CLIENT)) {
            if (text.contains("RCU") || lowerText.contains("beancomm") || text.contains("翼数")) {
                return PLATFORM_C_CLIENT_RCU;
            }
            return PLATFORM_C_CLIENT;
        }

        if (text.contains("B端小程序") || lowerText.contains("b_client")) {
            return PLATFORM_B_CLIENT;
        }
        if (text.contains("C端RCU") || text.contains("小程序RCU") || lowerText.contains("c_client_rcu")) {
            return PLATFORM_C_CLIENT_RCU;
        }
        if (text.contains("后台RCU") || text.contains("PC端RCU") || lowerText.contains("admin_rcu")) {
            return PLATFORM_ADMIN_RCU;
        }
        if (lowerText.contains("beancomm") || text.contains("翼数") || text.contains("RCU") || StrUtil.startWithIgnoreCase(cmd, "B4") || StrUtil.startWithIgnoreCase(cmd, "B5")) {
            return PLATFORM_BEANCOMM;
        }
        if (text.contains("蓝牙") || text.contains("小程序") || lowerText.contains("profile")) {
            return PLATFORM_C_CLIENT;
        }
        return PLATFORM_UNKNOWN;
    }

    public static String getPlatformSourceName(String platformSource) {
        if (StrUtil.equalsIgnoreCase(platformSource, PLATFORM_NEXLOKO_SELF_GATEWAY)) {
            return "NexLoko自有网关";
        }
        if (StrUtil.equalsIgnoreCase(platformSource, PLATFORM_C_CLIENT_RCU)) {
            return "C端RCU下发";
        }
        if (StrUtil.equalsIgnoreCase(platformSource, PLATFORM_ADMIN_RCU)) {
            return "后台RCU下发";
        }
        if (StrUtil.equalsIgnoreCase(platformSource, PLATFORM_BEANCOMM)) {
            return "RCU网关";
        }
        if (StrUtil.equalsIgnoreCase(platformSource, PLATFORM_C_CLIENT)) {
            return "C端小程序";
        }
        if (StrUtil.equalsIgnoreCase(platformSource, PLATFORM_B_CLIENT)) {
            return "B端小程序";
        }
        if (StrUtil.equalsIgnoreCase(platformSource, PLATFORM_FACTORY_TEST)) {
            return "工厂测试";
        }
        if (StrUtil.equalsIgnoreCase(platformSource, PLATFORM_OPEN_API)) {
            return "OpenAPI";
        }
        return "未知来源";
    }
}