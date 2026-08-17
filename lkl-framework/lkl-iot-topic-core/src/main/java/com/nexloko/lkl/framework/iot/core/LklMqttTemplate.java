package com.nexloko.lkl.framework.iot.core;

import java.util.concurrent.CompletableFuture;

/**
 * MQTT 发布/订阅统一模板。
 *
 * <p>上层业务不直接依赖 HiveMQ Client 的 MQTT3/MQTT5 API，统一通过该接口发布二进制 payload。</p>
 */
public interface LklMqttTemplate {

    CompletableFuture<Void> publish(LklMqttPublishRequest request);

    CompletableFuture<Void> publish(String topic, String payload);

    CompletableFuture<Void> publish(String topic, String payload, int qos);

    CompletableFuture<Void> publish(String topic, byte[] payload, int qos, boolean retained);

    CompletableFuture<Void> subscribe(String topicFilter, int qos);

    CompletableFuture<Void> unsubscribe(String topicFilter);

    boolean isConnected();

    MqttProtocolVersion protocolVersion();
}
