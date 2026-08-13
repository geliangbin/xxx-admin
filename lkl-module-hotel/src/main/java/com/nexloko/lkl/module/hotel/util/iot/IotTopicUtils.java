package com.nexloko.lkl.module.hotel.util.iot;

/**
 * 自建 EMQX MQTT 平台 Topic 与连接身份工具。
 *
 * <p>最终 Topic 固定使用：</p>
 * <pre>sys/${product_key}/${device_mac}/thing/...</pre>
 */
public final class IotTopicUtils {

    private IotTopicUtils() {
    }

    public static String clientId(String productKey, String deviceMac) {
        return productKey + "." + deviceMac;
    }

    public static String username(String productKey, String deviceMac) {
        return deviceMac + "&" + productKey;
    }

    public static String thingPrefix(String productKey, String deviceMac) {
        return "sys/" + productKey + "/" + deviceMac + "/thing";
    }

    public static String topicFilter(String productKey, String deviceMac) {
        return thingPrefix(productKey, deviceMac) + "/#";
    }

    public static String propertyPost(String productKey, String deviceMac) {
        return thingPrefix(productKey, deviceMac) + "/event/property/post";
    }

    public static String musicChan(String productKey, String deviceMac) {
        return thingPrefix(productKey, deviceMac) + "/service/music/chan";
    }

    public static String musicChanReply(String productKey, String deviceMac) {
        return thingPrefix(productKey, deviceMac) + "/service/music/chan_reply";
    }

}
