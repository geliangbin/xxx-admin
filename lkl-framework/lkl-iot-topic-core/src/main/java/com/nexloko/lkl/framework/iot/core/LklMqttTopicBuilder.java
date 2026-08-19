package com.nexloko.lkl.framework.iot.core;

/**
 * LKL MQTT Topic 构建器。
 *
 * <p>核心业务 Topic 保持单一上下行：</p>
 * <ul>
 *     <li>上行：sys/{productKey}/{gatewayMac}/thing/event</li>
 *     <li>下行：sys/{productKey}/{gatewayMac}/thing/service</li>
 * </ul>
 *
 * <p>同时提供可扩展方法构建 event/service 后缀路径，例如 thing/event/property/post，
 * 便于后续把历史多层级 Topic 作为兼容能力逐步打开。</p>
 */
public final class LklMqttTopicBuilder {

    public static final String ROOT = "sys";
    public static final String THING = "thing";
    public static final String EVENT = "event";
    public static final String SERVICE = "service";
    public static final String DEFAULT_SHARE_GROUP = "group";

    private LklMqttTopicBuilder() {
    }

    /**
     * 构建上行 Topic：网关 -> 云端。
     */
    public static String event(String productKey, String gatewayMac) {
        return thing(productKey, gatewayMac, EVENT);
    }

    /**
     * 构建下行 Topic：云端 -> 网关。
     */
    public static String service(String productKey, String gatewayMac) {
        return thing(productKey, gatewayMac, SERVICE);
    }

    /**
     * 构建基础业务 Topic。action 只允许 event/service。
     */
    public static String thing(String productKey, String gatewayMac, String action) {
        return thing(productKey, gatewayMac, action, new String[0]);
    }

    /**
     * 构建可扩展业务 Topic：sys/{productKey}/{gatewayMac}/thing/{event|service}/{path...}。
     */
    public static String thing(String productKey, String gatewayMac, String action, String... path) {
        StringBuilder builder = new StringBuilder();
        builder.append(ROOT)
                .append('/').append(requireTopicLevel(productKey, "productKey"))
                .append('/').append(LklMqttTopicParser.normalizeMac(requireTopicLevel(gatewayMac, "gatewayMac")))
                .append('/').append(THING)
                .append('/').append(normalizeAction(action));
        if (path != null) {
            for (String level : path) {
                builder.append('/').append(requireTopicLevel(level, "thingPath"));
            }
        }
        return builder.toString();
    }

    /**
     * 后台统一订阅上行消息：$share/group/sys/+/+/thing/event。
     */
    public static String sharedEvent() {
        return sharedEvent(DEFAULT_SHARE_GROUP);
    }

    /**
     * 后台按指定共享组订阅上行消息。
     */
    public static String sharedEvent(String group) {
        return "$share/" + requireTopicLevel(group, "group") + "/" + ROOT + "/+/+/" + THING + "/" + EVENT;
    }

    /**
     * 后台按指定共享组订阅所有上行业务消息：$share/group/sys/+/+/thing/event/#。
     */
    public static String sharedEventAll(String group) {
        return "$share/" + requireTopicLevel(group, "group") + "/" + ROOT + "/+/+/" + THING + "/" + EVENT + "/#";
    }

    /**
     * 系统 Topic：EMQX 客户端上线事件。
     */
    public static String sysClientConnected() {
        return "$SYS/brokers/+/clients/+/connected";
    }

    /**
     * 系统 Topic：EMQX 客户端离线事件。
     */
    public static String sysClientDisconnected() {
        return "$SYS/brokers/+/clients/+/disconnected";
    }

    /**
     * 兼容旧代码：所有上行统一映射到 event。
     */
    @Deprecated
    public static String propertyPost(String productKey, String gatewayMac) {
        return event(productKey, gatewayMac);
    }

    /**
     * 兼容旧代码：所有下行统一映射到 service。
     */
    @Deprecated
    public static String propertySet(String productKey, String gatewayMac) {
        return service(productKey, gatewayMac);
    }

    @Deprecated
    public static String eventPost(String productKey, String gatewayMac) {
        return event(productKey, gatewayMac);
    }

    @Deprecated
    public static String commandInvoke(String productKey, String gatewayMac) {
        return service(productKey, gatewayMac);
    }

    @Deprecated
    public static String commandReply(String productKey, String gatewayMac) {
        return event(productKey, gatewayMac);
    }

    @Deprecated
    public static String serviceCall(String productKey, String gatewayMac) {
        return service(productKey, gatewayMac);
    }

    @Deprecated
    public static String serviceReply(String productKey, String gatewayMac) {
        return event(productKey, gatewayMac);
    }

    @Deprecated
    public static String online(String productKey, String gatewayMac) {
        return event(productKey, gatewayMac);
    }

    @Deprecated
    public static String offline(String productKey, String gatewayMac) {
        return event(productKey, gatewayMac);
    }

    @Deprecated
    public static String otaUpgrade(String productKey, String gatewayMac) {
        return service(productKey, gatewayMac);
    }

    @Deprecated
    public static String sharedAll(String group) {
        return sharedEventAll(group);
    }

    private static String normalizeAction(String action) {
        String value = requireTopicLevel(action, "action").replaceFirst("^/+", "");
        if (EVENT.equals(value) || SERVICE.equals(value)) {
            return value;
        }
        throw new IllegalArgumentException("LKL业务Topic只允许event/service: " + action);
    }

    private static String requireTopicLevel(String value, String name) {
        if (value == null || value.trim().isEmpty()) {
            throw new IllegalArgumentException(name + "不能为空");
        }
        String trimmed = value.trim();
        if (trimmed.contains("/") || trimmed.contains("+") || trimmed.contains("#")) {
            throw new IllegalArgumentException(name + "不能包含/、+、#: " + value);
        }
        return trimmed;
    }
}
