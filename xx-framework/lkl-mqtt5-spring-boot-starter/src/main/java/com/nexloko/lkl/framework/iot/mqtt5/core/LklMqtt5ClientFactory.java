package com.nexloko.lkl.framework.iot.mqtt5.core;

import com.hivemq.client.mqtt.mqtt5.Mqtt5Client;
import com.hivemq.client.mqtt.MqttProxyProtocol;
import com.hivemq.client.mqtt.lifecycle.MqttDisconnectSource;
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

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import java.util.concurrent.atomic.AtomicLong;

/**
 * HiveMQ MQTT5 客户端工厂。
 */
public class LklMqtt5ClientFactory {

    private static final Logger log = LoggerFactory.getLogger(LklMqtt5ClientFactory.class);

    public Mqtt5AsyncClient create(LklMqtt5Properties properties, AtomicBoolean connected,
                                   LklMqtt5ConnectionState connectionState,
                                   List<LklMqttConnectionListener> listeners) {
        validateProperties(properties);
        List<LklMqttConnectionListener> safeListeners = listeners == null ? Collections.emptyList() : listeners;
        AtomicReference<Mqtt5AsyncClient> clientRef = new AtomicReference<>();
        // Every CONNECT/DISCONNECT invalidates older asynchronous SUBACK callbacks.
        AtomicLong connectionGeneration = new AtomicLong();

        var builder = Mqtt5Client.builder()
                .identifier(requireText(properties.getClientId(), "lkl.iot.mqtt5.client-id"))
                .serverHost(requireText(properties.getHost(), "lkl.iot.mqtt5.host"))
                .serverPort(properties.getPort())
                .addConnectedListener(context -> {
                    long generation = connectionGeneration.incrementAndGet();
                    connected.set(false);
                    connectionState.markTransportConnected();
                    log.info("【MQTT5连接成功，等待订阅READY】clientId={}, broker={}:{}, autoReconnect={}, generation={}",
                            properties.getClientId(), properties.getHost(), properties.getPort(),
                            properties.isAutoReconnect(), generation);
                    // Failure in a business listener must not block the required subscriptions.
                    for (LklMqttConnectionListener listener : safeListeners) {
                        try {
                            listener.onConnected(properties.getClientId());
                        } catch (Exception ex) {
                            log.error("【MQTT5业务连接监听器异常】clientId={}", properties.getClientId(), ex);
                        }
                    }
                    subscribeUntilReady(clientRef.get(), properties, connected, connectionState,
                            connectionGeneration, generation);
                })
                .addDisconnectedListener(context -> {
                    long generation = connectionGeneration.incrementAndGet();
                    connected.set(false);
                    Throwable cause = context.getCause();
                    connectionState.markDisconnected(cause);
                    // The automatic reconnect strategy is the primary recovery mechanism.
                    // Reaffirm the intent for non-user disconnects; never reconnect after an explicit stop().
                    if (properties.isAutoReconnect() && context.getSource() != MqttDisconnectSource.USER) {
                        context.getReconnector().reconnect(true);
                    }
                    log.warn("【MQTT5连接断开】clientId={}, generation={}, source={}, retry={}, retryDelayMs={}, cause={}",
                            properties.getClientId(), generation, context.getSource(),
                            context.getReconnector().isReconnect(),
                            context.getReconnector().getDelay(TimeUnit.MILLISECONDS),
                            cause == null ? "normal" : cause.getMessage(), cause);
                    for (LklMqttConnectionListener listener : safeListeners) {
                        try {
                            listener.onDisconnected(properties.getClientId(), cause);
                        } catch (Exception ex) {
                            log.error("【MQTT5业务断开监听器异常】clientId={}", properties.getClientId(), ex);
                        }
                    }
                });

        // Critical: put credentials in the CLIENT defaults, not only connectWith().
        // Otherwise an automatically reconstructed CONNECT can lose its credentials.
        if (hasText(properties.getUsername()) && properties.getPassword() != null) {
            builder.simpleAuth()
                    .username(properties.getUsername())
                    .password(properties.getPassword().getBytes(StandardCharsets.UTF_8))
                    .applySimpleAuth();
        }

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
        Mqtt5AsyncClient client = builder.buildAsync();
        clientRef.set(client);
        return client;
    }

    /**
     * Retry a failed subscription without losing a healthy TCP connection.
     * A stale completion cannot override the state of a newer MQTT session.
     */
    private void subscribeUntilReady(Mqtt5AsyncClient client, LklMqtt5Properties properties,
                                     AtomicBoolean ready, LklMqtt5ConnectionState state,
                                     AtomicLong currentGeneration, long generation) {
        if (currentGeneration.get() != generation || !state.isTransportConnected()) {
            return;
        }
        subscribeConfiguredTopics(client, properties).whenComplete((unused, failure) -> {
            if (currentGeneration.get() != generation || !state.isTransportConnected()) {
                log.debug("【MQTT5忽略旧连接订阅结果】clientId={}, generation={}",
                        properties.getClientId(), generation);
                return;
            }
            if (failure == null) {
                state.markReady();
                log.info("【MQTT5 READY】clientId={}, generation={}，连接与必需订阅均已就绪",
                        properties.getClientId(), generation);
                return;
            }
            ready.set(false);
            state.markSubscriptionFailed(failure);
            log.error("【MQTT5订阅失败，15秒后重试】clientId={}, generation={}，暂不允许业务下行",
                    properties.getClientId(), generation, failure);
            CompletableFuture.delayedExecutor(15, TimeUnit.SECONDS).execute(() ->
                    subscribeUntilReady(client, properties, ready, state, currentGeneration, generation));
        });
    }

    private CompletableFuture<Void> subscribeConfiguredTopics(Mqtt5AsyncClient client, LklMqtt5Properties properties) {
        if (client == null) {
            return failedFuture(new IllegalStateException("MQTT5 client尚未初始化"));
        }
        if (!properties.isResubscribeOnReconnect()) {
            log.info("【MQTT5默认订阅跳过】resubscribeOnReconnect=false, clientId={}", properties.getClientId());
            return CompletableFuture.completedFuture(null);
        }
        List<LklMqttSubscription> subscriptions = properties.getSubscriptions();
        if (subscriptions == null || subscriptions.isEmpty()) {
            log.warn("【MQTT5未配置默认订阅】clientId={}，按无必需订阅处理为READY", properties.getClientId());
            return CompletableFuture.completedFuture(null);
        }
        List<CompletableFuture<Void>> futures = new ArrayList<>();
        for (LklMqttSubscription subscription : subscriptions) {
            if (subscription == null || !hasText(subscription.getTopicFilter())) {
                return failedFuture(new IllegalArgumentException("MQTT5默认订阅topicFilter不能为空"));
            }
            if (!LklMqttTopicMatcher.isValidTopicFilter(subscription.getTopicFilter())) {
                return failedFuture(new IllegalArgumentException("非法MQTT5默认订阅topicFilter: " + subscription.getTopicFilter()));
            }
            if (subscription.isNoLocal() && LklMqttTopicMatcher.isSharedSubscription(subscription.getTopicFilter())) {
                return failedFuture(new IllegalArgumentException("MQTT5共享订阅不能启用noLocal: " + subscription.getTopicFilter()));
            }
            CompletableFuture<Void> future = client.subscribeWith()
                    .topicFilter(subscription.getTopicFilter().trim())
                    .qos(toQos(subscription.getQos()))
                    .noLocal(subscription.isNoLocal())
                    .retainAsPublished(subscription.isRetainAsPublished())
                    .retainHandling(toRetainHandling(subscription.getRetainHandling()))
                    .send()
                    .thenAccept(ack -> {
                        if (hasSubAckError(ack)) {
                            throw new IllegalStateException("MQTT5默认订阅被Broker拒绝: topicFilter="
                                    + subscription.getTopicFilter() + ", reasonCodes=" + subAckReasonCodes(ack)
                                    + ", reasonString=" + subAckReasonString(ack));
                        }
                        log.info("【MQTT5默认订阅成功】clientId={}, topicFilter={}, qos={}, noLocal={}, retainAsPublished={}, retainHandling={}, reasonCodes={}",
                                properties.getClientId(), subscription.getTopicFilter(), subscription.getQos(),
                                subscription.isNoLocal(), subscription.isRetainAsPublished(), subscription.getRetainHandling(),
                                subAckReasonCodes(ack));
                    });
            futures.add(future);
        }
        return CompletableFuture.allOf(futures.toArray(new CompletableFuture[0]));
    }

    private CompletableFuture<Void> failedFuture(Throwable throwable) {
        CompletableFuture<Void> future = new CompletableFuture<>();
        future.completeExceptionally(throwable);
        return future;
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

    private void validateProperties(LklMqtt5Properties properties) {
        if (properties == null) {
            throw new IllegalArgumentException("lkl.iot.mqtt5配置不能为空");
        }
        requireText(properties.getClientId(), "lkl.iot.mqtt5.client-id");
        requireText(properties.getHost(), "lkl.iot.mqtt5.host");
        requireRange(properties.getPort(), 1, 65535, "lkl.iot.mqtt5.port");
        requireRange(properties.getKeepAliveSeconds(), 0, 65535, "lkl.iot.mqtt5.keep-alive-seconds");
        requireRange(properties.getReceiveMaximum(), 1, 65535, "lkl.iot.mqtt5.receive-maximum");
        if (properties.getMaximumPacketSize() <= 0) {
            throw new IllegalArgumentException("lkl.iot.mqtt5.maximum-packet-size必须>0");
        }
        requireRange(properties.getTopicAliasMaximum(), 0, 65535, "lkl.iot.mqtt5.topic-alias-maximum");
        if (properties.getSessionExpiryIntervalSeconds() < 0) {
            throw new IllegalArgumentException("lkl.iot.mqtt5.session-expiry-interval-seconds不能<0");
        }
        if (properties.getReconnectInitialDelaySeconds() < 0 || properties.getReconnectMaxDelaySeconds() < 0
                || properties.getReconnectInitialDelaySeconds() > properties.getReconnectMaxDelaySeconds()) {
            throw new IllegalArgumentException("MQTT自动重连延迟非法：initial必须>=0且<=max");
        }
        if (properties.getProxy() != null && properties.getProxy().isEnabled()) {
            requireText(properties.getProxy().getHost(), "lkl.iot.mqtt5.proxy.host");
            requireRange(properties.getProxy().getPort(), 1, 65535, "lkl.iot.mqtt5.proxy.port");
            if (properties.getProxy().getHandshakeTimeoutMillis() <= 0) {
                throw new IllegalArgumentException("lkl.iot.mqtt5.proxy.handshake-timeout-millis必须>0");
            }
        }
        if (properties.getWill() != null && properties.getWill().isEnabled()) {
            toQos(properties.getWill().getQos());
            if (properties.getWill().getDelaySeconds() < 0) {
                throw new IllegalArgumentException("lkl.iot.mqtt5.will.delay-seconds不能<0");
            }
        }
        if (properties.getSubscriptions() != null) {
            for (LklMqttSubscription subscription : properties.getSubscriptions()) {
                if (subscription != null) {
                    toQos(subscription.getQos());
                }
            }
        }
    }

    private void requireRange(long value, long min, long max, String propertyName) {
        if (value < min || value > max) {
            throw new IllegalArgumentException(propertyName + "必须在" + min + "~" + max + "之间，实际=" + value);
        }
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
