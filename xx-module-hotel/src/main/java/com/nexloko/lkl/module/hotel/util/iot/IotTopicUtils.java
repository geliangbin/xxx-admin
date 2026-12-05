package com.nexloko.lkl.module.hotel.util.iot;

/**
 * 自建 EMQX MQTT 平台 Topic 与连接身份工具。
 *
 * <p>业务 Topic 统一只有两个：</p>
 * <ul>
 *     <li>上行：sys/${product_key}/${device_mac}/thing/event</li>
 *     <li>下行：sys/${product_key}/${device_mac}/thing/service</li>
 * </ul>
 */
public final class IotTopicUtils {

    private IotTopicUtils() {
    }

    /** EMQX client_id：productKey.deviceMac。 */
    public static String clientId(String productKey, String deviceMac) {
        return productKey + "." + normalizeMac(deviceMac);
    }

    /** EMQX username：deviceMac&productKey。 */
    public static String username(String productKey, String deviceMac) {
        return normalizeMac(deviceMac) + "&" + productKey;
    }

    public static String thingPrefix(String productKey, String deviceMac) {
        return "sys/" + productKey + "/" + normalizeMac(deviceMac) + "/thing";
    }

    /** 设备只允许订阅自身 thing 下的业务 Topic。 */
    public static String topicFilter(String productKey, String deviceMac) {
        return thingPrefix(productKey, deviceMac) + "/#";
    }

    /** 上行：网关 -> 云端。 */
    public static String event(String productKey, String deviceMac) {
        return thingPrefix(productKey, deviceMac) + "/event";
    }

    /** 下行：云端 -> 网关。 */
    public static String service(String productKey, String deviceMac) {
        return thingPrefix(productKey, deviceMac) + "/service";
    }

    /** 后台统一订阅上行。 */
    public static String sharedEvent(String group) {
        return "$share/" + group + "/sys/+/+/thing/event";
    }

    /** 兼容旧调用：属性上报统一映射为 event。 */
    @Deprecated
    public static String propertyPost(String productKey, String deviceMac) {
        return event(productKey, deviceMac);
    }

    /** 兼容旧调用：下行功能统一映射为 service。 */
    @Deprecated
    public static String musicChan(String productKey, String deviceMac) {
        return service(productKey, deviceMac);
    }

    /** 兼容旧调用：回复也统一从 event 上行。 */
    @Deprecated
    public static String musicChanReply(String productKey, String deviceMac) {
        return event(productKey, deviceMac);
    }

    private static String normalizeMac(String deviceMac) {
        if (deviceMac == null) {
            return null;
        }
        return deviceMac.replace(":", "")
                .replace("-", "")
                .replace(" ", "")
                .toUpperCase();
    }
}
