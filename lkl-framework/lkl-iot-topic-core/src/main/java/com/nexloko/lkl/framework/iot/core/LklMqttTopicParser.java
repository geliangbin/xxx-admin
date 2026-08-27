package com.nexloko.lkl.framework.iot.core;

import java.util.Arrays;
import java.util.Optional;

/**
 * LKL MQTT Topic 解析器。
 *
 * <p>默认业务 Topic：sys/{productKey}/{gatewayMac}/thing/event|service。</p>
 * <p>为了兼容后续扩展，也允许：sys/{productKey}/{gatewayMac}/thing/event/xxx 或
 * sys/{productKey}/{gatewayMac}/thing/service/xxx。EMQX 的 $SYS/... 系统 Topic 不在这里解析。</p>
 */
public final class LklMqttTopicParser {

    private LklMqttTopicParser() {
    }

    public static Optional<LklMqttTopicInfo> tryParse(String topic) {
        try {
            return Optional.of(parse(topic));
        } catch (RuntimeException ex) {
            return Optional.empty();
        }
    }

    public static LklMqttTopicInfo parse(String topic) {
        if (topic == null || topic.trim().isEmpty()) {
            throw new IllegalArgumentException("MQTT topic不能为空");
        }
        String[] levels = topic.trim().split("/", -1);
        int offset = 0;
        boolean shared = false;
        String group = null;
        if (levels.length >= 3 && "$share".equals(levels[0])) {
            shared = true;
            group = requireLevel(levels[1], "shareGroup", topic);
            offset = 2;
        }
        if (levels.length - offset < 5) {
            throw new IllegalArgumentException("非法LKL业务Topic，格式必须是sys/{productKey}/{gatewayMac}/thing/event|service[/path...]: " + topic);
        }
        String root = levels[offset];
        if (!LklMqttTopicBuilder.ROOT.equals(root)) {
            throw new IllegalArgumentException("非法Topic根路径，必须是sys: " + topic);
        }
        String productKey = requireLevel(levels[offset + 1], "productKey", topic);
        String deviceMac = normalizeMac(requireLevel(levels[offset + 2], "gatewayMac", topic));
        if (deviceMac == null) {
            throw new IllegalArgumentException("Topic中的gatewayMac必须是12位HEX: " + topic);
        }
        String domain = requireLevel(levels[offset + 3], "domain", topic);
        if (!LklMqttTopicBuilder.THING.equals(domain)) {
            throw new IllegalArgumentException("非法业务域，必须是thing: " + topic);
        }
        String[] path = Arrays.copyOfRange(levels, offset + 4, levels.length);
        String action = path[0];
        if (!LklMqttTopicBuilder.EVENT.equals(action) && !LklMqttTopicBuilder.SERVICE.equals(action)) {
            throw new IllegalArgumentException("非法业务动作，只允许event/service: " + topic);
        }
        for (String level : path) {
            requireLevel(level, "thingPath", topic);
        }
        return new LklMqttTopicInfo(shared, group, root, productKey, deviceMac, domain, path);
    }

    public static String normalizeMac(String mac) {
        if (mac == null) {
            return null;
        }
        String value = mac.replace(":", "")
                .replace("-", "")
                .replace(" ", "")
                .toUpperCase();
        return value.matches("^[0-9A-F]{12}$") ? value : null;
    }

    private static String requireLevel(String value, String name, String topic) {
        if (value == null || value.trim().isEmpty() || "+".equals(value) || "#".equals(value)) {
            throw new IllegalArgumentException("Topic中的" + name + "不能为空或通配符: " + topic);
        }
        return value.trim();
    }
}
