package com.nexloko.lkl.framework.iot.core;

/**
 * MQTT5 Retain Handling 订阅选项。
 *
 * <p>MQTT3 不支持该选项，MQTT3 Starter 会忽略该字段。</p>
 */
public enum LklMqttRetainHandling {

    /**
     * 建立订阅时总是发送匹配的保留消息。
     */
    SEND,

    /**
     * 只有该订阅是新建订阅时才发送匹配的保留消息。
     */
    SEND_IF_SUBSCRIPTION_DOES_NOT_EXIST,

    /**
     * 建立订阅时不发送保留消息。
     */
    DO_NOT_SEND
}
