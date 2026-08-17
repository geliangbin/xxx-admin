package com.nexloko.lkl.framework.iot.core;

/**
 * MQTT 订阅配置。
 *
 * <p>该对象作为 MQTT3 / MQTT5 的统一订阅模型：MQTT3 只使用 topicFilter 和 qos，
 * MQTT5 会额外使用 noLocal、retainAsPublished、retainHandling、subscriptionIdentifier。</p>
 */
public class LklMqttSubscription {

    /**
     * 订阅过滤器，例如：$share/group/sys/+/+/thing/event。
     */
    private String topicFilter;

    /**
     * QoS 等级：0、1、2。
     */
    private int qos = 1;

    /**
     * MQTT5 专用：不接收自己发布的消息。MQTT3 会忽略该字段。
     *
     * <p>注意：MQTT5 规范不允许共享订阅开启 noLocal。</p>
     */
    private boolean noLocal;

    /**
     * MQTT5 专用：保留消息原始 retain 标记。MQTT3 会忽略该字段。
     */
    private boolean retainAsPublished;

    /**
     * MQTT5 专用：订阅建立时如何处理 retained message。MQTT3 会忽略该字段。
     */
    private LklMqttRetainHandling retainHandling = LklMqttRetainHandling.SEND;

    /**
     * MQTT5 专用：订阅标识符，取值范围 1~268435455。为空表示不设置。MQTT3 会忽略该字段。
     */
    private Integer subscriptionIdentifier;

    public LklMqttSubscription() {
    }

    public LklMqttSubscription(String topicFilter, int qos) {
        this.topicFilter = topicFilter;
        this.qos = qos;
    }

    public static LklMqttSubscription of(String topicFilter, int qos) {
        return new LklMqttSubscription(topicFilter, qos);
    }

    public LklMqttSubscription topicFilter(String topicFilter) {
        this.topicFilter = topicFilter;
        return this;
    }

    public LklMqttSubscription qos(int qos) {
        this.qos = qos;
        return this;
    }

    public LklMqttSubscription noLocal(boolean noLocal) {
        this.noLocal = noLocal;
        return this;
    }

    public LklMqttSubscription retainAsPublished(boolean retainAsPublished) {
        this.retainAsPublished = retainAsPublished;
        return this;
    }

    public LklMqttSubscription retainHandling(LklMqttRetainHandling retainHandling) {
        this.retainHandling = retainHandling == null ? LklMqttRetainHandling.SEND : retainHandling;
        return this;
    }

    public LklMqttSubscription subscriptionIdentifier(Integer subscriptionIdentifier) {
        this.subscriptionIdentifier = subscriptionIdentifier;
        return this;
    }

    public boolean isSharedSubscription() {
        return LklMqttTopicMatcher.isSharedSubscription(topicFilter);
    }

    public String getTopicFilter() {
        return topicFilter;
    }

    public void setTopicFilter(String topicFilter) {
        this.topicFilter = topicFilter;
    }

    public int getQos() {
        return qos;
    }

    public void setQos(int qos) {
        this.qos = qos;
    }

    public boolean isNoLocal() {
        return noLocal;
    }

    public void setNoLocal(boolean noLocal) {
        this.noLocal = noLocal;
    }

    public boolean isRetainAsPublished() {
        return retainAsPublished;
    }

    public void setRetainAsPublished(boolean retainAsPublished) {
        this.retainAsPublished = retainAsPublished;
    }

    public LklMqttRetainHandling getRetainHandling() {
        return retainHandling == null ? LklMqttRetainHandling.SEND : retainHandling;
    }

    public void setRetainHandling(LklMqttRetainHandling retainHandling) {
        this.retainHandling = retainHandling == null ? LklMqttRetainHandling.SEND : retainHandling;
    }

    public Integer getSubscriptionIdentifier() {
        return subscriptionIdentifier;
    }

    public void setSubscriptionIdentifier(Integer subscriptionIdentifier) {
        this.subscriptionIdentifier = subscriptionIdentifier;
    }
}
