package com.nexloko.lkl.framework.iot.mqtt3.core;

import com.hivemq.client.mqtt.datatypes.MqttQos;
import com.hivemq.client.mqtt.mqtt3.Mqtt3AsyncClient;
import com.nexloko.lkl.framework.iot.core.LklMqttPublishRequest;
import com.nexloko.lkl.framework.iot.core.LklMqttSubscription;
import com.nexloko.lkl.framework.iot.core.LklMqttTemplate;
import com.nexloko.lkl.framework.iot.core.LklMqttTopicMatcher;
import com.nexloko.lkl.framework.iot.core.MqttProtocolVersion;
import com.nexloko.lkl.framework.iot.core.util.LklHexUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.charset.StandardCharsets;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * MQTT3 发布、订阅模板。
 *
 * <p>当前仅作为兼容组件保留；新链路优先使用 MQTT5。</p>
 */
public class LklMqtt3Template implements LklMqttTemplate {

    private static final Logger log = LoggerFactory.getLogger(LklMqtt3Template.class);

    private final Mqtt3AsyncClient client;
    private final AtomicBoolean connected;

    public LklMqtt3Template(Mqtt3AsyncClient client, AtomicBoolean connected) {
        this.client = client;
        this.connected = connected;
    }

    @Override
    public CompletableFuture<Void> publish(LklMqttPublishRequest request) {
        if (request == null) {
            return failed("MQTT发布请求不能为空");
        }
        if (!hasText(request.getTopic())) {
            return failed("MQTT topic不能为空");
        }
        if (!isConnected()) {
            return failed("MQTT3客户端尚未连接，禁止发布: topic=" + request.getTopic());
        }

        byte[] payload = request.getPayload();
        return client.publishWith()
                .topic(request.getTopic().trim())
                .payload(payload)
                .qos(toQos(request.getQos()))
                .retain(request.isRetained())
                .send()
                .thenAccept(ack -> log.info("【MQTT3发布成功】topic={}, qos={}, retained={}, payloadBytes={}, payloadHex={}",
                        request.getTopic(), request.getQos(), request.isRetained(),
                        payload.length, LklHexUtils.abbreviateHex(payload, 120)));
    }

    @Override
    public CompletableFuture<Void> publish(String topic, String payload) {
        return publish(topic, payload, 1);
    }

    @Override
    public CompletableFuture<Void> publish(String topic, String payload, int qos) {
        return publish(topic, payload == null ? new byte[0] : payload.getBytes(StandardCharsets.UTF_8), qos, false);
    }

    @Override
    public CompletableFuture<Void> publish(String topic, byte[] payload, int qos, boolean retained) {
        return publish(LklMqttPublishRequest.of(topic, payload).qos(qos).retained(retained));
    }

    @Override
    public CompletableFuture<Void> subscribe(String topicFilter, int qos) {
        return subscribe(LklMqttSubscription.of(topicFilter, qos));
    }

    @Override
    public CompletableFuture<Void> subscribe(LklMqttSubscription subscription) {
        if (subscription == null) {
            return failed("MQTT订阅配置不能为空");
        }
        if (!hasText(subscription.getTopicFilter())) {
            return failed("MQTT topicFilter不能为空");
        }
        if (!LklMqttTopicMatcher.isValidTopicFilter(subscription.getTopicFilter())) {
            return failed("非法MQTT topicFilter: " + subscription.getTopicFilter());
        }
        if (!isConnected()) {
            return failed("MQTT3客户端尚未连接，禁止订阅: topicFilter=" + subscription.getTopicFilter());
        }
        return client.subscribeWith()
                .topicFilter(subscription.getTopicFilter().trim())
                .qos(toQos(subscription.getQos()))
                .send()
                .thenAccept(ack -> log.info("【MQTT3订阅成功】topicFilter={}, qos={}，MQTT5增强订阅选项已忽略",
                        subscription.getTopicFilter(), subscription.getQos()));
    }

    @Override
    public CompletableFuture<Void> unsubscribe(String topicFilter) {
        if (!hasText(topicFilter)) {
            return failed("MQTT topicFilter不能为空");
        }
        if (!isConnected()) {
            return failed("MQTT3客户端尚未连接，禁止取消订阅: topicFilter=" + topicFilter);
        }
        return client.unsubscribeWith()
                .topicFilter(topicFilter.trim())
                .send()
                .thenAccept(ack -> log.info("【MQTT3取消订阅成功】topicFilter={}", topicFilter));
    }

    @Override
    public boolean isConnected() {
        return connected.get();
    }

    @Override
    public MqttProtocolVersion protocolVersion() {
        return MqttProtocolVersion.MQTT_3_1_1;
    }

    private MqttQos toQos(int qos) {
        return qos == 0 ? MqttQos.AT_MOST_ONCE : qos == 2 ? MqttQos.EXACTLY_ONCE : MqttQos.AT_LEAST_ONCE;
    }

    private boolean hasText(String value) {
        return value != null && !value.trim().isEmpty();
    }

    private CompletableFuture<Void> failed(String msg) {
        CompletableFuture<Void> future = new CompletableFuture<>();
        future.completeExceptionally(new IllegalArgumentException(msg));
        return future;
    }
}
