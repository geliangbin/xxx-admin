package com.nexloko.lkl.framework.iot.mqtt5.core;

import com.hivemq.client.mqtt.MqttGlobalPublishFilter;
import com.hivemq.client.mqtt.datatypes.MqttQos;
import com.hivemq.client.mqtt.mqtt5.Mqtt5AsyncClient;
import com.nexloko.lkl.framework.iot.core.LklMqttConnectionListener;
import com.nexloko.lkl.framework.iot.core.LklMqttMessage;
import com.nexloko.lkl.framework.iot.core.LklMqttMessageDispatcher;
import com.nexloko.lkl.framework.iot.core.LklMqttTemplate;
import com.nexloko.lkl.framework.iot.core.MqttProtocolVersion;
import com.nexloko.lkl.framework.iot.core.util.LklHexUtils;
import com.nexloko.lkl.framework.iot.mqtt5.config.LklMqtt5Properties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.SmartLifecycle;

import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * MQTT5 生命周期管理：启动连接、注册接收回调、停机断开。
 *
 * <p>默认订阅不再放到 connect().thenRun() 里做，而是放到客户端 connected listener 中处理。
 * 这样首次连接和自动重连成功后都会重新订阅，避免断线重连后 Topic 订阅丢失。</p>
 */
public class LklMqtt5LifecycleManager implements SmartLifecycle {

    private static final Logger log = LoggerFactory.getLogger(LklMqtt5LifecycleManager.class);

    private final Mqtt5AsyncClient client;
    private final LklMqtt5Properties properties;
    @SuppressWarnings("unused")
    private final LklMqttTemplate template;
    private final LklMqttMessageDispatcher dispatcher;
    private final List<LklMqttConnectionListener> listeners;
    private final AtomicBoolean running = new AtomicBoolean(false);

    public LklMqtt5LifecycleManager(Mqtt5AsyncClient client,
                                    LklMqtt5Properties properties,
                                    LklMqttTemplate template,
                                    LklMqttMessageDispatcher dispatcher,
                                    List<LklMqttConnectionListener> listeners) {
        this.client = client;
        this.properties = properties;
        this.template = template;
        this.dispatcher = dispatcher;
        this.listeners = listeners == null ? Collections.emptyList() : listeners;
    }

    @Override
    public void start() {
        if (!properties.isEnabled()) {
            log.info("【MQTT5未启用】lkl.iot.mqtt5.enabled=false");
            return;
        }
        if (!running.compareAndSet(false, true)) {
            return;
        }

        registerPublishCallback();

        log.info("【MQTT5开始连接】clientId={}, broker={}:{}, cleanStart={}, keepAlive={}s, sessionExpiry={}s",
                properties.getClientId(), properties.getHost(), properties.getPort(),
                properties.isCleanStart(), properties.getKeepAliveSeconds(),
                properties.getSessionExpiryIntervalSeconds());

        connect().thenRun(() -> log.info("【MQTT5连接请求完成】clientId={}", properties.getClientId()))
                .exceptionally(ex -> {
                    running.set(false);
                    listeners.forEach(listener -> listener.onConnectFailed(properties.getClientId(), ex));
                    log.error("【MQTT5连接失败】clientId={}, broker={}:{}",
                            properties.getClientId(), properties.getHost(), properties.getPort(), ex);
                    return null;
                });
    }

    private void registerPublishCallback() {
        client.publishes(MqttGlobalPublishFilter.ALL, publish -> {
            Map<String, String> userProperties = new LinkedHashMap<>();
            publish.getUserProperties().asList()
                    .forEach(property -> userProperties.put(property.getName().toString(), property.getValue().toString()));

            LklMqttMessage message = new LklMqttMessage(
                    publish.getTopic().toString(),
                    publish.getPayloadAsBytes(),
                    publish.getQos().getCode(),
                    publish.isRetain(),
                    MqttProtocolVersion.MQTT_5_0,
                    userProperties);

            log.debug("【MQTT5收到消息】topic={}, qos={}, retained={}, payloadBytes={}, payloadHex={}",
                    message.getTopic(), message.getQos(), message.isRetained(),
                    message.getPayloadLength(), LklHexUtils.abbreviateHex(message.getPayload(), 120));
            dispatcher.dispatch(message);
        });
    }

    private CompletableFuture<?> connect() {
        var builder = client.connectWith()
                .cleanStart(properties.isCleanStart())
                .keepAlive(properties.getKeepAliveSeconds())
                .sessionExpiryInterval(properties.getSessionExpiryIntervalSeconds())
                .restrictions()
                .receiveMaximum(properties.getReceiveMaximum())
                .maximumPacketSize(properties.getMaximumPacketSize())
                .topicAliasMaximum(properties.getTopicAliasMaximum())
                .applyRestrictions();

        if (hasAuth()) {
            builder.simpleAuth()
                    .username(properties.getUsername())
                    .password(properties.getPassword().getBytes(StandardCharsets.UTF_8))
                    .applySimpleAuth();
        }
        if (properties.getWill() != null && properties.getWill().isEnabled()) {
            String willTopic = properties.getWill().resolveTopic();
            if (willTopic == null || willTopic.trim().isEmpty()) {
                throw new IllegalArgumentException("启用MQTT5遗嘱时，必须配置will.topic或will.product-key/will.device-mac");
            }
            builder.willPublish()
                    .topic(willTopic)
                    .payload(resolveWillPayload())
                    .qos(toQos(properties.getWill().getQos()))
                    .retain(properties.getWill().isRetained())
                    .delayInterval(properties.getWill().getDelaySeconds())
                    .applyWillPublish();
            log.info("【MQTT5遗嘱已配置】clientId={}, willTopic={}, qos={}, retained={}, delaySeconds={}",
                    properties.getClientId(), willTopic, properties.getWill().getQos(),
                    properties.getWill().isRetained(), properties.getWill().getDelaySeconds());
        }
        return builder.send();
    }

    @Override
    public void stop() {
        if (running.compareAndSet(true, false)) {
            log.info("【MQTT5开始断开】clientId={}", properties.getClientId());
            client.disconnect().whenComplete((ack, ex) -> {
                if (ex != null) {
                    log.error("【MQTT5断开异常】clientId={}", properties.getClientId(), ex);
                    return;
                }
                log.info("【MQTT5断开完成】clientId={}", properties.getClientId());
            });
        }
    }

    @Override
    public boolean isRunning() {
        return running.get();
    }

    @Override
    public boolean isAutoStartup() {
        return true;
    }

    @Override
    public int getPhase() {
        return Integer.MAX_VALUE - 2000;
    }

    private boolean hasAuth() {
        return properties.getUsername() != null && !properties.getUsername().trim().isEmpty()
                && properties.getPassword() != null;
    }

    private byte[] resolveWillPayload() {
        String hex = properties.getWill().getPayloadHex();
        return hex == null || hex.trim().isEmpty() ? new byte[0] : LklHexUtils.fromHex(hex);
    }

    private MqttQos toQos(int qos) {
        return qos == 0 ? MqttQos.AT_MOST_ONCE : qos == 2 ? MqttQos.EXACTLY_ONCE : MqttQos.AT_LEAST_ONCE;
    }
}
