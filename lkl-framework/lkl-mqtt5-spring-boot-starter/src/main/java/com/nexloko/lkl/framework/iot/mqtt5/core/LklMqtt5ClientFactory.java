package com.nexloko.lkl.framework.iot.mqtt5.core;

import com.hivemq.client.mqtt.MqttClient;
import com.hivemq.client.mqtt.MqttProxyProtocol;
import com.hivemq.client.mqtt.datatypes.MqttQos;
import com.hivemq.client.mqtt.mqtt5.Mqtt5AsyncClient;
import com.hivemq.client.mqtt.mqtt5.message.subscribe.Mqtt5RetainHandling;
import com.hivemq.client.mqtt.mqtt5.message.subscribe.suback.Mqtt5SubAck;
import com.hivemq.client.mqtt.mqtt5.message.subscribe.suback.Mqtt5SubAckReasonCode;
import com.nexloko.lkl.framework.iot.core.LklMqttConnectionListener;
import com.nexloko.lkl.framework.iot.core.LklMqttRetainHandling;
import com.nexloko.lkl.framework.iot.core.LklMqttSubscription;
import com.nexloko.lkl.framework.iot.core.LklMqttTopicMatcher;
import com.nexloko.lkl.framework.iot.mqtt5.config.LklMqtt5Properties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

/**
 * HiveMQ MQTT5 客户端工厂。
 */
public class LklMqtt5ClientFactory {

    private static final Logger log = LoggerFactory.getLogger(LklMqtt5ClientFactory.class);

    public Mqtt5AsyncClient create(LklMqtt5Properties properties, AtomicBoolean connected,
                                   List<LklMqttConnectionListener> listeners) {
        List<LklMqttConnectionListener> safeListeners = listeners == null ? Collections.emptyList() : listeners;
        AtomicReference<Mqtt5AsyncClient> clientRef = new AtomicReference<>();

        com.hivemq.client.mqtt.MqttClientBuilder builder = MqttClient.builder()
                .identifier(requireText(properties.getClientId(), "lkl.iot.mqtt5.client-id"))
                .serverHost(requireText(properties.getHost(), "lkl.iot.mqtt5.host"))
                .serverPort(properties.getPort())
                .addConnectedListener(context -> {
                    connected.set(true);
                    log.info("【MQTT5连接成功】clientId={}, broker={}:{}, autoReconnect={}, resubscribeOnReconnect={}",
                            properties.getClientId(), properties.getHost(), properties.getPort(),
                            properties.isAutoReconnect(), properties.isResubscribeOnReconnect());
                    safeListeners.forEach(listener -> listener.onConnected(properties.getClientId()));
                    subscribeConfiguredTopics(clientRef.get(), properties);
                })
                .addDisconnectedListener(context -> {
                    connected.set(false);
                    Throwable cause = context.getCause();
                    log.warn("【MQTT5连接断开】clientId={}, cause={}", properties.getClientId(),
                            cause == null ? "normal" : cause.getMessage(), cause);
                    safeListeners.forEach(listener -> listener.onDisconnected(properties.getClientId(), cause));
                });

        if (properties.isSslEnabled()) {
            builder.sslWithDefaultConfig();
        }
        if (properties.isWebSocketEnabled()) {
            builder.webSocketConfig()
                    .serverPath(resolveWebSocketServerPath(properties.getWebSocketServerPath()))
                    .subprotocol(resolveWebSocketSubprotocol(properties.getWebSocketSubprotocol()))
                    .applyWebSocketConfig();
            log.info("【MQTT5启用WebSocket】clientId={}, path={}, subprotocol={}",
                    properties.getClientId(), properties.getWebSocketServerPath(), properties.getWebSocketSubprotocol());
        }
        if (properties.getProxy() != null && properties.getProxy().isEnabled()) {
            var proxyBuilder = builder.transportConfig()
                    .proxyConfig()
                    .protocol(toProxyProtocol(properties.getProxy().getProtocol()))
                    .host(requireText(properties.getProxy().getHost(), "lkl.iot.mqtt5.proxy.host"))
                    .port(properties.getProxy().getPort());
            if (hasText(properties.getProxy().getUsername())) {
                proxyBuilder.username(properties.getProxy().getUsername().trim());
            }
            if (properties.getProxy().getPassword() != null) {
                proxyBuilder.password(properties.getProxy().getPassword());
            }
            proxyBuilder.handshakeTimeout(properties.getProxy().getHandshakeTimeoutMillis(), TimeUnit.MILLISECONDS)
                    .applyProxyConfig()
                    .applyTransportConfig();
            log.info("【MQTT5启用代理】clientId={}, protocol={}, proxy={}:{}",
                    properties.getClientId(), properties.getProxy().getProtocol(),
                    properties.getProxy().getHost(), properties.getProxy().getPort());
        }
        if (properties.isAutoReconnect()) {
            builder.automaticReconnect()
                    .initialDelay(properties.getReconnectInitialDelaySeconds(), TimeUnit.SECONDS)
                    .maxDelay(properties.getReconnectMaxDelaySeconds(), TimeUnit.SECONDS)
                    .applyAutomaticReconnect();
        }
        Mqtt5AsyncClient client = builder.useMqttVersion5().buildAsync();
        clientRef.set(client);
        return client;
    }

    private void subscribeConfiguredTopics(Mqtt5AsyncClient client, LklMqtt5Properties properties) {
        if (client == null) {
            log.warn("【MQTT5默认订阅跳过】client尚未初始化，clientId={}", properties.getClientId());
            return;
        }
        if (!properties.isResubscribeOnReconnect()) {
            log.info("【MQTT5默认订阅跳过】resubscribeOnReconnect=false, clientId={}", properties.getClientId());
            return;
        }
        List<LklMqttSubscription> subscriptions = properties.getSubscriptions();
        if (subscriptions == null || subscriptions.isEmpty()) {
            log.warn("【MQTT5未配置默认订阅】clientId={}", properties.getClientId());
            return;
        }
        for (LklMqttSubscription subscription : subscriptions) {
            if (subscription == null || !hasText(subscription.getTopicFilter())) {
                log.warn("【MQTT5默认订阅跳过】topicFilter为空，clientId={}", properties.getClientId());
                continue;
            }
            if (!LklMqttTopicMatcher.isValidTopicFilter(subscription.getTopicFilter())) {
                log.error("【MQTT5默认订阅跳过】非法topicFilter，clientId={}, topicFilter={}",
                        properties.getClientId(), subscription.getTopicFilter());
                continue;
            }
            if (subscription.isNoLocal() && LklMqttTopicMatcher.isSharedSubscription(subscription.getTopicFilter())) {
                log.error("【MQTT5默认订阅跳过】共享订阅不能启用noLocal，clientId={}, topicFilter={}",
                        properties.getClientId(), subscription.getTopicFilter());
                continue;
            }
            client.subscribeWith()
                    .topicFilter(subscription.getTopicFilter().trim())
                    .qos(toQos(subscription.getQos()))
                    .noLocal(subscription.isNoLocal())
                    .retainAsPublished(subscription.isRetainAsPublished())
                    .retainHandling(toRetainHandling(subscription.getRetainHandling()))
                    .send()
                    .whenComplete((ack, ex) -> {
                        if (ex != null) {
                            log.error("【MQTT5默认订阅失败】clientId={}, topicFilter={}, qos={}, retainHandling={}",
                                    properties.getClientId(), subscription.getTopicFilter(), subscription.getQos(),
                                    subscription.getRetainHandling(), ex);
                            return;
                        }
                        if (hasSubAckError(ack)) {
                            log.error("【MQTT5默认订阅被Broker拒绝】clientId={}, topicFilter={}, qos={}, reasonCodes={}, reasonString={}. "
                                            + "如果这里出现 NOT_AUTHORIZED / TOPIC_FILTER_INVALID / UNSPECIFIED_ERROR，"
                                            + "说明 EMQX 认证/ACL/系统Topic权限不允许订阅该Topic，Java不会收到任何消息。",
                                    properties.getClientId(), subscription.getTopicFilter(), subscription.getQos(),
                                    subAckReasonCodes(ack), subAckReasonString(ack));
                            return;
                        }
                        log.info("【MQTT5默认订阅成功】clientId={}, topicFilter={}, qos={}, noLocal={}, retainAsPublished={}, retainHandling={}, reasonCodes={}",
                                properties.getClientId(), subscription.getTopicFilter(), subscription.getQos(),
                                subscription.isNoLocal(), subscription.isRetainAsPublished(), subscription.getRetainHandling(),
                                subAckReasonCodes(ack));
                    });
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

    private String resolveWebSocketServerPath(String value) {
        String path = hasText(value) ? value.trim() : "mqtt";
        while (path.startsWith("/")) {
            path = path.substring(1);
        }
        return path.isEmpty() ? "mqtt" : path;
    }

    private String resolveWebSocketSubprotocol(String value) {
        return hasText(value) ? value.trim() : "mqtt";
    }

    private MqttQos toQos(int qos) {
        return qos == 0 ? MqttQos.AT_MOST_ONCE : qos == 2 ? MqttQos.EXACTLY_ONCE : MqttQos.AT_LEAST_ONCE;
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

    private MqttProxyProtocol toProxyProtocol(String protocol) {
        if (!hasText(protocol)) {
            return MqttProxyProtocol.HTTP;
        }
        String value = protocol.trim().replace('-', '_').toUpperCase();
        switch (value) {
            case "SOCKS4":
            case "SOCKS_4":
                return MqttProxyProtocol.SOCKS_4;
            case "SOCKS5":
            case "SOCKS_5":
                return MqttProxyProtocol.SOCKS_5;
            case "HTTP":
            default:
                return MqttProxyProtocol.HTTP;
        }
    }

    private boolean hasText(String value) {
        return value != null && !value.trim().isEmpty();
    }

    private String requireText(String value, String propertyName) {
        if (!hasText(value)) {
            throw new IllegalArgumentException(propertyName + "不能为空");
        }
        return value.trim();
    }
}
