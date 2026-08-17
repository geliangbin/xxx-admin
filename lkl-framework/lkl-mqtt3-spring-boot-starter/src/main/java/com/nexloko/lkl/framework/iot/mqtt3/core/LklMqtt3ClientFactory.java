package com.nexloko.lkl.framework.iot.mqtt3.core;

import com.hivemq.client.mqtt.MqttClient;
import com.hivemq.client.mqtt.datatypes.MqttQos;
import com.hivemq.client.mqtt.mqtt3.Mqtt3AsyncClient;
import com.nexloko.lkl.framework.iot.core.LklMqttConnectionListener;
import com.nexloko.lkl.framework.iot.core.LklMqttSubscription;
import com.nexloko.lkl.framework.iot.mqtt3.config.LklMqtt3Properties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Collections;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

/**
 * HiveMQ MQTT3 客户端工厂。
 *
 * <p>MQTT3 当前仅保留组件能力，运行期默认不启用；如果后续需要兼容 MQTT 3.1.1 设备，
 * 可单独启用该 starter，并确保 MQTT3/MQTT5 不要同时创建统一 {@code LklMqttTemplate}。</p>
 */
public class LklMqtt3ClientFactory {

    private static final Logger log = LoggerFactory.getLogger(LklMqtt3ClientFactory.class);

    public Mqtt3AsyncClient create(LklMqtt3Properties properties,
                                   AtomicBoolean connected,
                                   List<LklMqttConnectionListener> listeners) {
        List<LklMqttConnectionListener> safeListeners = listeners == null ? Collections.emptyList() : listeners;
        AtomicReference<Mqtt3AsyncClient> clientRef = new AtomicReference<>();

        com.hivemq.client.mqtt.MqttClientBuilder builder = MqttClient.builder()
                .identifier(requireText(properties.getClientId(), "lkl.iot.mqtt3.client-id"))
                .serverHost(requireText(properties.getHost(), "lkl.iot.mqtt3.host"))
                .serverPort(properties.getPort())
                .addConnectedListener(context -> {
                    connected.set(true);
                    log.info("【MQTT3连接成功】clientId={}, broker={}:{}, autoReconnect={}, resubscribeOnReconnect={}",
                            properties.getClientId(), properties.getHost(), properties.getPort(),
                            properties.isAutoReconnect(), properties.isResubscribeOnReconnect());
                    safeListeners.forEach(listener -> listener.onConnected(properties.getClientId()));
                    subscribeConfiguredTopics(clientRef.get(), properties);
                })
                .addDisconnectedListener(context -> {
                    connected.set(false);
                    Throwable cause = context.getCause();
                    log.warn("【MQTT3连接断开】clientId={}, cause={}", properties.getClientId(),
                            cause == null ? "normal" : cause.getMessage(), cause);
                    safeListeners.forEach(listener -> listener.onDisconnected(properties.getClientId(), cause));
                });

        if (properties.isSslEnabled()) {
            builder.sslWithDefaultConfig();
        }
        if (properties.isAutoReconnect()) {
            builder.automaticReconnect()
                    .initialDelay(properties.getReconnectInitialDelaySeconds(), TimeUnit.SECONDS)
                    .maxDelay(properties.getReconnectMaxDelaySeconds(), TimeUnit.SECONDS)
                    .applyAutomaticReconnect();
        }

        Mqtt3AsyncClient client = builder.useMqttVersion3().buildAsync();
        clientRef.set(client);
        return client;
    }

    private void subscribeConfiguredTopics(Mqtt3AsyncClient client, LklMqtt3Properties properties) {
        if (client == null) {
            log.warn("【MQTT3默认订阅跳过】client尚未初始化，clientId={}", properties.getClientId());
            return;
        }
        if (!properties.isResubscribeOnReconnect()) {
            log.info("【MQTT3默认订阅跳过】resubscribeOnReconnect=false, clientId={}", properties.getClientId());
            return;
        }
        List<LklMqttSubscription> subscriptions = properties.getSubscriptions();
        if (subscriptions == null || subscriptions.isEmpty()) {
            log.warn("【MQTT3未配置默认订阅】clientId={}", properties.getClientId());
            return;
        }
        for (LklMqttSubscription subscription : subscriptions) {
            if (subscription == null || !hasText(subscription.getTopicFilter())) {
                log.warn("【MQTT3默认订阅跳过】topicFilter为空，clientId={}", properties.getClientId());
                continue;
            }
            client.subscribeWith()
                    .topicFilter(subscription.getTopicFilter().trim())
                    .qos(toQos(subscription.getQos()))
                    .send()
                    .whenComplete((ack, ex) -> {
                        if (ex != null) {
                            log.error("【MQTT3默认订阅失败】clientId={}, topicFilter={}, qos={}",
                                    properties.getClientId(), subscription.getTopicFilter(), subscription.getQos(), ex);
                            return;
                        }
                        log.info("【MQTT3默认订阅成功】clientId={}, topicFilter={}, qos={}",
                                properties.getClientId(), subscription.getTopicFilter(), subscription.getQos());
                    });
        }
    }

    private MqttQos toQos(int qos) {
        return qos == 0 ? MqttQos.AT_MOST_ONCE : qos == 2 ? MqttQos.EXACTLY_ONCE : MqttQos.AT_LEAST_ONCE;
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
