package com.nexloko.lkl.framework.iot.mqtt5.core;

import com.hivemq.client.mqtt.datatypes.MqttQos;
import com.hivemq.client.mqtt.mqtt5.Mqtt5AsyncClient;
import com.hivemq.client.mqtt.mqtt5.message.publish.Mqtt5PayloadFormatIndicator;
import com.hivemq.client.mqtt.mqtt5.message.subscribe.Mqtt5RetainHandling;
import com.hivemq.client.mqtt.mqtt5.message.subscribe.suback.Mqtt5SubAck;
import com.hivemq.client.mqtt.mqtt5.message.subscribe.suback.Mqtt5SubAckReasonCode;
import com.nexloko.lkl.framework.iot.core.LklMqttPublishRequest;
import com.nexloko.lkl.framework.iot.core.LklMqttRetainHandling;
import com.nexloko.lkl.framework.iot.core.LklMqttSubscription;
import com.nexloko.lkl.framework.iot.core.LklMqttTemplate;
import com.nexloko.lkl.framework.iot.core.LklMqttTopicMatcher;
import com.nexloko.lkl.framework.iot.core.MqttProtocolVersion;
import com.nexloko.lkl.framework.iot.core.util.LklMqttPayloadLogSanitizer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Map;
import java.util.stream.Collectors;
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
    private final LklMqtt5ConnectionState connectionState;

    public LklMqtt5Template(Mqtt5AsyncClient client, AtomicBoolean connected,
                            LklMqtt5ConnectionState connectionState) {
        this.client = client;
        this.connected = connected;
        this.connectionState = connectionState;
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
            return failed(connectionState.notReadyMessage("发布", "topic=" + request.getTopic()));
        }

        String currentGateway = extractGatewayMacFromTopic(request.getTopic());
        byte[] payload = request.getPayload();

        log.info(
                ">>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>> "
                        + "【当前网关={}】【LklMqtt5Template.publish()】【调用前】"
                        + "[topic={}]"
                        + "[qos={}]"
                        + "[retained={}]"
                        + "[payloadBytes={}] "
                        + ">>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>",
                currentGateway,
                request.getTopic(),
                request.getQos(),
                request.isRetained(),
                payload == null ? 0 : payload.length
        );
        var builder = client.publishWith()
                .topic(request.getTopic().trim())
                .payload(payload)
                .qos(toQos(request.getQos()))
                .retain(request.isRetained());
        if (request.getContentType() != null) {
            builder.contentType(request.getContentType());
        }
        if (Boolean.TRUE.equals(request.getPayloadUtf8())) {
            builder.payloadFormatIndicator(Mqtt5PayloadFormatIndicator.UTF_8);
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
                .thenRun(() -> {
                    log.info(
                            "<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<< "
                                    + "【当前网关={}】【LklMqtt5Template.publish()】【调用后-成功】"
                                    + "[topic={}]"
                                    + "[qos={}]"
                                    + "[retained={}]"
                                    + "[payloadBytes={}] "
                                    + "<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<",
                            currentGateway,
                            request.getTopic(),
                            request.getQos(),
                            request.isRetained(),
                            payload.length
                    );
                    log.info("【MQTT5发布成功】topic={}, qos={}, retained={}, payloadBytes={}, payloadHex={}",
                            request.getTopic(), request.getQos(), request.isRetained(),
                            payload.length, LklMqttPayloadLogSanitizer.safeHex(payload, 120));
                })
                .whenComplete((ignored, ex) -> {
                    if (ex != null) {
                        log.error(
                                "!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!! "
                                        + "【当前网关={}】【LklMqtt5Template.publish()】【调用后-失败】"
                                        + "[topic={}]"
                                        + "[qos={}]"
                                        + "[retained={}]"
                                        + "[error={}] "
                                        + "!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!",
                                currentGateway,
                                request.getTopic(),
                                request.getQos(),
                                request.isRetained(),
                                ex.getMessage(),
                                ex
                        );
                    }
                });
    }

    @Override
    public CompletableFuture<Void> publish(String topic, String payload) {
        return publish(topic, payload, 1);
    }

    @Override
    public CompletableFuture<Void> publish(String topic, String payload, int qos) {
        return publish(LklMqttPublishRequest.of(topic, payload).qos(qos));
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
        if (subscription.isNoLocal() && LklMqttTopicMatcher.isSharedSubscription(subscription.getTopicFilter())) {
            return failed("MQTT5共享订阅不允许开启noLocal: " + subscription.getTopicFilter());
        }
        if (!isConnected()) {
            return failed(connectionState.notReadyMessage("订阅", "topicFilter=" + subscription.getTopicFilter()));
        }
        return client.subscribeWith()
                .topicFilter(subscription.getTopicFilter().trim())
                .qos(toQos(subscription.getQos()))
                .noLocal(subscription.isNoLocal())
                .retainAsPublished(subscription.isRetainAsPublished())
                .retainHandling(toRetainHandling(subscription.getRetainHandling()))
                .send()
                .thenAccept(ack -> {
                    if (hasSubAckError(ack)) {
                        String message = "MQTT5订阅被Broker拒绝: topicFilter=" + subscription.getTopicFilter()
                                + ", reasonCodes=" + subAckReasonCodes(ack)
                                + ", reasonString=" + subAckReasonString(ack);
                        log.error("【MQTT5订阅被Broker拒绝】{}", message);
                        throw new IllegalStateException(message);
                    }
                    log.info("【MQTT5订阅成功】topicFilter={}, qos={}, noLocal={}, retainAsPublished={}, retainHandling={}, reasonCodes={}",
                            subscription.getTopicFilter(), subscription.getQos(), subscription.isNoLocal(),
                            subscription.isRetainAsPublished(), subscription.getRetainHandling(), subAckReasonCodes(ack));
                });
    }

    @Override
    public CompletableFuture<Void> unsubscribe(String topicFilter) {
        if (!hasText(topicFilter)) {
            return failed("MQTT topicFilter不能为空");
        }
        if (!isConnected()) {
            return failed(connectionState.notReadyMessage("取消订阅", "topicFilter=" + topicFilter));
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
    public Map<String, Object> diagnostics() {
        Map<String, Object> values = connectionState.diagnostics();
        values.put("protocolVersion", MqttProtocolVersion.MQTT_5_0.name());
        return values;
    }

    @Override
    public MqttProtocolVersion protocolVersion() {
        return MqttProtocolVersion.MQTT_5_0;
    }

    private MqttQos toQos(int qos) {
        switch (qos) {
            case 0: return MqttQos.AT_MOST_ONCE;
            case 1: return MqttQos.AT_LEAST_ONCE;
            case 2: return MqttQos.EXACTLY_ONCE;
            default: throw new IllegalArgumentException("MQTT QoS只允许0/1/2，实际=" + qos);
        }
    }

    private Mqtt5RetainHandling toRetainHandling(LklMqttRetainHandling retainHandling) {
        LklMqttRetainHandling value = retainHandling == null ? LklMqttRetainHandling.SEND : retainHandling;
        switch (value) {
            case DO_NOT_SEND:
                return Mqtt5RetainHandling.DO_NOT_SEND;
            case SEND_IF_SUBSCRIPTION_DOES_NOT_EXIST:
                return Mqtt5RetainHandling.SEND_IF_SUBSCRIPTION_DOES_NOT_EXIST;
            case SEND:
            default:
                return Mqtt5RetainHandling.SEND;
        }
    }

    private boolean hasSubAckError(Mqtt5SubAck ack) {
        return ack != null
                && ack.getReasonCodes() != null
                && ack.getReasonCodes().stream().anyMatch(Mqtt5SubAckReasonCode::isError);
    }

    private String subAckReasonCodes(Mqtt5SubAck ack) {
        if (ack == null || ack.getReasonCodes() == null) {
            return "[]";
        }
        return ack.getReasonCodes().stream()
                .map(code -> code.name() + "(" + code.getCode() + ")")
                .collect(Collectors.joining(",", "[", "]"));
    }

    private String subAckReasonString(Mqtt5SubAck ack) {
        if (ack == null || ack.getReasonString().isEmpty()) {
            return "";
        }
        return ack.getReasonString().get().toString();
    }

    /**
     * 从统一业务 Topic sys/{productKey}/{gatewayMac}/thing/{direction} 提取当前网关 MAC。
     * 非统一 Topic 返回 UNKNOWN，仅用于日志，不参与业务判断。
     */
    private String extractGatewayMacFromTopic(String topic) {
        if (!hasText(topic)) {
            return "UNKNOWN";
        }
        String[] parts = topic.trim().split("/");
        if (parts.length >= 5
                && "sys".equals(parts[0])
                && "thing".equals(parts[3])
                && hasText(parts[2])) {
            return parts[2].trim().toUpperCase();
        }
        return "UNKNOWN";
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
