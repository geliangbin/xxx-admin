package com.nexloko.lkl.framework.iot.core;

import java.util.Arrays;

/**
 * LKL MQTT Topic 解析结果。
 */
public class LklMqttTopicInfo {

    private final boolean sharedSubscription;
    private final String shareGroup;
    private final String root;
    private final String productKey;
    private final String deviceMac;
    private final String domain;
    private final String[] path;

    public LklMqttTopicInfo(boolean sharedSubscription, String shareGroup, String root,
                            String productKey, String deviceMac, String domain, String[] path) {
        this.sharedSubscription = sharedSubscription;
        this.shareGroup = shareGroup;
        this.root = root;
        this.productKey = productKey;
        this.deviceMac = deviceMac;
        this.domain = domain;
        this.path = path == null ? new String[0] : Arrays.copyOf(path, path.length);
    }

    public boolean isSharedSubscription() {
        return sharedSubscription;
    }

    public String getShareGroup() {
        return shareGroup;
    }

    public String getRoot() {
        return root;
    }

    public String getProductKey() {
        return productKey;
    }

    public String getDeviceMac() {
        return deviceMac;
    }

    public String getDomain() {
        return domain;
    }

    public String[] getPath() {
        return Arrays.copyOf(path, path.length);
    }

    /**
     * thing 后面的完整业务路径，例如 event、service、event/property/post。
     */
    public String getThingPath() {
        return String.join("/", path);
    }

    /**
     * thing 后面的第一段动作，当前只允许 event 或 service。
     */
    public String getThingAction() {
        return path.length == 0 ? null : path[0];
    }

    public boolean isThingPath(String pathExpression) {
        return getThingPath().equals(pathExpression);
    }

    public boolean isBusinessTopic() {
        return LklMqttTopicBuilder.ROOT.equals(root) && LklMqttTopicBuilder.THING.equals(domain);
    }

    public boolean isEvent() {
        return isBusinessTopic() && path.length >= 1 && LklMqttTopicBuilder.EVENT.equals(path[0]);
    }

    public boolean isService() {
        return isBusinessTopic() && path.length >= 1 && LklMqttTopicBuilder.SERVICE.equals(path[0]);
    }

    @Override
    public String toString() {
        return "LklMqttTopicInfo{" + root + '/' + productKey + '/' + deviceMac + '/' + domain + '/'
                + Arrays.toString(path) + '}';
    }
}
