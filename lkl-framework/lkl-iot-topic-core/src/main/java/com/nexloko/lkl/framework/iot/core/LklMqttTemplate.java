package com.nexloko.lkl.framework.iot.core;

import java.util.LinkedHashMap;
import java.util.Map;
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

    /**
     * 使用十六进制字符串发布二进制 payload。
     */
    default CompletableFuture<Void> publishHex(String topic, String payloadHex, int qos, boolean retained) {
        return publish(LklMqttPublishRequest.ofHex(topic, payloadHex).qos(qos).retained(retained));
    }

    CompletableFuture<Void> subscribe(String topicFilter, int qos);

    /**
     * 使用统一订阅对象订阅。MQTT5 实现会使用 noLocal/retainAsPublished/retainHandling 等增强选项；
     * MQTT3 实现只会使用 topicFilter 和 qos。
     */
    default CompletableFuture<Void> subscribe(LklMqttSubscription subscription) {
        if (subscription == null) {
            CompletableFuture<Void> future = new CompletableFuture<>();
            future.completeExceptionally(new IllegalArgumentException("MQTT订阅配置不能为空"));
            return future;
        }
        return subscribe(subscription.getTopicFilter(), subscription.getQos());
    }

    CompletableFuture<Void> unsubscribe(String topicFilter);

    boolean isConnected();

    /**
     * 返回当前 MQTT 客户端诊断信息。默认实现只提供协议与连接布尔值；
     * 具体 MQTT 实现可补充 clientId、Broker、连接阶段、最近错误等信息。
     */
    default Map<String, Object> diagnostics() {
        Map<String, Object> values = new LinkedHashMap<>();
        values.put("protocolVersion", protocolVersion() == null ? null : protocolVersion().name());
        values.put("connected", isConnected());
        return values;
    }

    MqttProtocolVersion protocolVersion();
}
