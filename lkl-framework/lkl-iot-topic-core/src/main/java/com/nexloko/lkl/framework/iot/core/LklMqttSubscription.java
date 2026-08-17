package com.nexloko.lkl.framework.iot.core;

/**
 * MQTT 订阅配置。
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
     */
    private boolean noLocal;

    /**
     * MQTT5 专用：保留消息原始 retain 标记。MQTT3 会忽略该字段。
     */
    private boolean retainAsPublished;

    public LklMqttSubscription() {
    }

    public LklMqttSubscription(String topicFilter, int qos) {
        this.topicFilter = topicFilter;
        this.qos = qos;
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
}
