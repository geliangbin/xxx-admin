package com.nexloko.lkl.framework.iot.core;

public final class LklMqttTopicMatcher {
    private LklMqttTopicMatcher() {}
    public static boolean match(String filter, String topic) {
        if (filter == null || topic == null) return false;
        String[] f = filter.split("/", -1);
        String[] t = topic.split("/", -1);
        int fi = 0, ti = 0;
        while (fi < f.length && ti < t.length) {
            if ("#".equals(f[fi])) return fi == f.length - 1;
            if (!"+".equals(f[fi]) && !f[fi].equals(t[ti])) return false;
            fi++; ti++;
        }
        if (fi == f.length && ti == t.length) return true;
        return fi == f.length - 1 && "#".equals(f[fi]);
    }
}
