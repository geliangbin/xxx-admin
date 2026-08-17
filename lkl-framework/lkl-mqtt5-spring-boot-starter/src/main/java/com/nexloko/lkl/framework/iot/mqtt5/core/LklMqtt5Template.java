package com.nexloko.lkl.framework.iot.mqtt5.core;

import com.hivemq.client.mqtt.datatypes.MqttQos;
import com.hivemq.client.mqtt.mqtt5.Mqtt5AsyncClient;
import com.hivemq.client.mqtt.mqtt5.message.publish.Mqtt5PayloadFormatIndicator;
import com.nexloko.lkl.framework.iot.core.LklMqttPublishRequest;
import com.nexloko.lkl.framework.iot.core.LklMqttTemplate;
import com.nexloko.lkl.framework.iot.core.MqttProtocolVersion;
import com.nexloko.lkl.framework.iot.core.util.LklHexUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * MQTT5 发布、订阅模板。
 *
 * <p>业务下行优先使用 {@link LklMqttPublishRequest#of(String, byte[])} 或
 * {@link LklMqttPublishRequest#ofHex(String, String)}，确保网关收到的是原始 byte[]。</p>
 */
public class LklMqtt5Template implements LklMqttTemplate {

    private static final Logger log = LoggerFactory.getLogger(LklMqtt5Template.class);

    private final Mqtt5AsyncClient client;
    private final AtomicBoolean connected;

    public LklMqtt5Template(Mqtt5AsyncClient client, AtomicBoolean connected) {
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
            return failed("MQTT5客户端尚未连接，禁止发布: topic=" + request.getTopic());
        }

        byte[] payload = request.getPayload();
        var builder = client.publishWith()
                .topic(request.getTopic().trim())
                .payload(payload)
                .qos(toQos(request.getQos()))
                .retain(request.isRetained());
        if (request.getContentType() != null) {
            builder.contentType(request.getContentType())
                    .payloadFormatIndicator(Mqtt5PayloadFormatIndicator.UTF_8);
        }
        if (request.getMessageExpiry() != null) {
            builder.messageExpiryInterval(request.getMessageExpiry().getSeconds());
        }
        if (request.getResponseTopic() != null) {
            builder.responseTopic(request.getResponseTopic());
        }
        if (request.getCorrelationData() != null) {
            builder.correlationData(request.getCorrelationData());
        }
        if (request.getUserProperties() != null && !request.getUserProperties().isEmpty()) {
            var userProperties = builder.userProperties();
            for (Map.Entry<String, String> entry : request.getUserProperties().entrySet()) {
                if (entry.getKey() != null && entry.getValue() != null) {
                    userProperties.add(entry.getKey(), entry.getValue());
                }
            }
            userProperties.applyUserProperties();
        }
        return builder.send()
                .thenAccept(result -> result.getError().ifPresent(ex -> {
                    throw new RuntimeException(ex);
                }))
                .thenRun(() -> log.info("【MQTT5发布成功】topic={}, qos={}, retained={}, payloadBytes={}, payloadHex={}",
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
        if (!hasText(topicFilter)) {
            return failed("MQTT topicFilter不能为空");
        }
        if (!isConnected()) {
            return failed("MQTT5客户端尚未连接，禁止订阅: topicFilter=" + topicFilter);
        }
        return client.subscribeWith()
                .topicFilter(topicFilter.trim())
                .qos(toQos(qos))
                .send()
                .thenAccept(ack -> log.info("【MQTT5订阅成功】topicFilter={}, qos={}", topicFilter, qos));
    }

    @Override
    public CompletableFuture<Void> unsubscribe(String topicFilter) {
        if (!hasText(topicFilter)) {
            return failed("MQTT topicFilter不能为空");
        }
        if (!isConnected()) {
            return failed("MQTT5客户端尚未连接，禁止取消订阅: topicFilter=" + topicFilter);
        }
        return client.unsubscribeWith()
                .topicFilter(topicFilter.trim())
                .send()
                .thenAccept(ack -> log.info("【MQTT5取消订阅成功】topicFilter={}", topicFilter));
    }

    @Override
    public boolean isConnected() {
        return connected.get();
    }

    @Override
    public MqttProtocolVersion protocolVersion() {
        return MqttProtocolVersion.MQTT_5_0;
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
