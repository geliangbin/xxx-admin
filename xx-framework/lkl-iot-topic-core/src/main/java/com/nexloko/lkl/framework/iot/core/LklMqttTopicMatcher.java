package com.nexloko.lkl.framework.iot.core;

/**
 * MQTT Topic Filter 匹配工具。
 *
 * <p>关键规则：</p>
 * <ul>
 *     <li># 只能单独占一个层级，并且必须是最后一个层级。</li>
 *     <li>+ 只能单独占一个层级。</li>
 *     <li>不以 $ 开头的过滤器不能匹配以 $ 开头的系统 Topic。</li>
 *     <li>$share/{group}/{filter} 是共享订阅语法，实际匹配时要去掉 $share/{group} 前缀。</li>
 * </ul>
 */
public final class LklMqttTopicMatcher {

    private LklMqttTopicMatcher() {
    }

    public static boolean match(String filter, String topic) {
        if (filter == null || topic == null) {
            return false;
        }
        if (!isValidTopicFilter(filter)) {
            return false;
        }
        String normalizedFilter = unwrapSharedSubscription(filter.trim());
        if (topic.startsWith("$") && !normalizedFilter.startsWith("$")) {
            return false;
        }
        String[] f = normalizedFilter.split("/", -1);
        String[] t = topic.split("/", -1);
        int fi = 0;
        int ti = 0;
        while (fi < f.length && ti < t.length) {
            if ("#".equals(f[fi])) {
                return fi == f.length - 1;
            }
            if (!"+".equals(f[fi]) && !f[fi].equals(t[ti])) {
                return false;
            }
            fi++;
            ti++;
        }
        if (fi == f.length && ti == t.length) {
            return true;
        }
        return fi == f.length - 1 && "#".equals(f[fi]);
    }

    public static boolean isSharedSubscription(String filter) {
        if (filter == null) {
            return false;
        }
        String[] levels = filter.split("/", -1);
        return levels.length >= 3
                && "$share".equals(levels[0])
                && hasText(levels[1])
                && hasText(levels[2]);
    }

    public static String unwrapSharedSubscription(String filter) {
        if (!isSharedSubscription(filter)) {
            return filter;
        }
        String[] levels = filter.split("/", -1);
        StringBuilder builder = new StringBuilder();
        for (int i = 2; i < levels.length; i++) {
            if (i > 2) {
                builder.append('/');
            }
            builder.append(levels[i]);
        }
        return builder.toString();
    }

    public static boolean isValidTopicFilter(String filter) {
        if (!hasText(filter)) {
            return false;
        }
        String normalized = filter.trim();
        if (isSharedSubscription(normalized)) {
            return isValidTopicFilter(unwrapSharedSubscription(normalized));
        }
        String[] levels = normalized.split("/", -1);
        for (int i = 0; i < levels.length; i++) {
            String level = levels[i];
            if (level.contains("#")) {
                if (!"#".equals(level) || i != levels.length - 1) {
                    return false;
                }
            }
            if (level.contains("+") && !"+".equals(level)) {
                return false;
            }
        }
        return true;
    }

    private static boolean hasText(String value) {
        return value != null && !value.trim().isEmpty();
    }
}
