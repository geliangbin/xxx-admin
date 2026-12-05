package com.nexloko.lkl.framework.iot.mqtt3.core;

import com.hivemq.client.mqtt.MqttGlobalPublishFilter;
import com.hivemq.client.mqtt.datatypes.MqttQos;
import com.hivemq.client.mqtt.mqtt3.Mqtt3AsyncClient;
import com.nexloko.lkl.framework.iot.core.LklMqttConnectionListener;
import com.nexloko.lkl.framework.iot.core.LklMqttMessage;
import com.nexloko.lkl.framework.iot.core.LklMqttMessageDispatcher;
import com.nexloko.lkl.framework.iot.core.LklMqttTemplate;
import com.nexloko.lkl.framework.iot.core.MqttProtocolVersion;
import com.nexloko.lkl.framework.iot.core.util.LklHexUtils;
import com.nexloko.lkl.framework.iot.mqtt3.config.LklMqtt3Properties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.SmartLifecycle;

import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * MQTT3 生命周期管理：启动连接、注册接收回调、停机断开。
 *
 * <p>MQTT3 当前作为兼容组件保留；运行期默认不启用。</p>
 */
public class LklMqtt3LifecycleManager implements SmartLifecycle {

    private static final Logger log = LoggerFactory.getLogger(LklMqtt3LifecycleManager.class);

    private final Mqtt3AsyncClient client;
    private final LklMqtt3Properties properties;
    @SuppressWarnings("unused")
    private final LklMqttTemplate template;
    private final LklMqttMessageDispatcher dispatcher;
    private final List<LklMqttConnectionListener> listeners;
    private final AtomicBoolean running = new AtomicBoolean(false);

    public LklMqtt3LifecycleManager(Mqtt3AsyncClient client,
                                    LklMqtt3Properties properties,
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
            log.info("【MQTT3未启用】lkl.iot.mqtt3.enabled=false");
            return;
        }
        if (!running.compareAndSet(false, true)) {
            return;
        }

        registerPublishCallback();

        log.info("【MQTT3开始连接】clientId={}, broker={}:{}, cleanSession={}, keepAlive={}s",
                properties.getClientId(), properties.getHost(), properties.getPort(),
                properties.isCleanSession(), properties.getKeepAliveSeconds());

        connect().thenRun(() -> log.info("【MQTT3连接请求完成】clientId={}", properties.getClientId()))
                .exceptionally(ex -> {
                    running.set(false);
                    listeners.forEach(listener -> listener.onConnectFailed(properties.getClientId(), ex));
                    log.error("【MQTT3连接失败】clientId={}, broker={}:{}",
                            properties.getClientId(), properties.getHost(), properties.getPort(), ex);
                    return null;
                });
    }

    private void registerPublishCallback() {
        client.publishes(MqttGlobalPublishFilter.ALL, publish -> {
            LklMqttMessage message = new LklMqttMessage(
                    publish.getTopic().toString(),
                    publish.getPayloadAsBytes(),
                    publish.getQos().getCode(),
                    publish.isRetain(),
                    MqttProtocolVersion.MQTT_3_1_1,
                    Collections.emptyMap());

            log.debug("【MQTT3收到消息】topic={}, qos={}, retained={}, payloadBytes={}, payloadHex={}",
                    message.getTopic(), message.getQos(), message.isRetained(),
                    message.getPayloadLength(), LklHexUtils.abbreviateHex(message.getPayload(), 120));
            dispatcher.dispatch(message);
        });
    }

    private CompletableFuture<?> connect() {
        var builder = client.connectWith()
                .cleanSession(properties.isCleanSession())
                .keepAlive(properties.getKeepAliveSeconds());

        if (hasAuth()) {
            builder.simpleAuth()
                    .username(properties.getUsername())
                    .password(properties.getPassword().getBytes(StandardCharsets.UTF_8))
                    .applySimpleAuth();
        }
        if (properties.getWill() != null && properties.getWill().isEnabled()) {
            String willTopic = properties.getWill().resolveTopic();
            if (willTopic == null || willTopic.trim().isEmpty()) {
                throw new IllegalArgumentException("启用MQTT3遗嘱时，必须配置will.topic或will.product-key/will.device-mac");
            }
            builder.willPublish()
                    .topic(willTopic)
                    .payload(resolveWillPayload())
                    .qos(toQos(properties.getWill().getQos()))
                    .retain(properties.getWill().isRetained())
                    .applyWillPublish();
            log.info("【MQTT3遗嘱已配置】clientId={}, willTopic={}, qos={}, retained={}",
                    properties.getClientId(), willTopic, properties.getWill().getQos(), properties.getWill().isRetained());
        }
        return builder.send();
    }

    @Override
    public void stop() {
        if (running.compareAndSet(true, false)) {
            log.info("【MQTT3开始断开】clientId={}", properties.getClientId());
            client.disconnect().whenComplete((ack, ex) -> {
                if (ex != null) {
                    log.error("【MQTT3断开异常】clientId={}", properties.getClientId(), ex);
                    return;
                }
                log.info("【MQTT3断开完成】clientId={}", properties.getClientId());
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
