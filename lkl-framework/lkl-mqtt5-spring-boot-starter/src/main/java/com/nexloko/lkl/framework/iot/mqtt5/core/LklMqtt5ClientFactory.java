package com.nexloko.lkl.framework.iot.mqtt5.core;

import com.hivemq.client.mqtt.MqttClient;
import com.hivemq.client.mqtt.mqtt5.Mqtt5AsyncClient;
import com.nexloko.lkl.framework.iot.core.LklMqttConnectionListener;
import com.nexloko.lkl.framework.iot.mqtt5.config.LklMqtt5Properties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * HiveMQ MQTT5 客户端工厂。
 */
public class LklMqtt5ClientFactory {

    private static final Logger log = LoggerFactory.getLogger(LklMqtt5ClientFactory.class);

    public Mqtt5AsyncClient create(LklMqtt5Properties properties, AtomicBoolean connected,
                                   List<LklMqttConnectionListener> listeners) {
        com.hivemq.client.mqtt.MqttClientBuilder builder = MqttClient.builder()
                .identifier(requireText(properties.getClientId(), "lkl.iot.mqtt5.client-id"))
                .serverHost(requireText(properties.getHost(), "lkl.iot.mqtt5.host"))
                .serverPort(properties.getPort())
                .addConnectedListener(context -> {
                    connected.set(true);
                    log.info("【MQTT5连接成功】clientId={}, broker={}:{}",
                            properties.getClientId(), properties.getHost(), properties.getPort());
                    listeners.forEach(listener -> listener.onConnected(properties.getClientId()));
                })
                .addDisconnectedListener(context -> {
                    connected.set(false);
                    Throwable cause = context.getCause();
                    log.warn("【MQTT5连接断开】clientId={}, cause={}", properties.getClientId(),
                            cause == null ? "unknown" : cause.getMessage());
                    listeners.forEach(listener -> listener.onDisconnected(properties.getClientId(), cause));
                });

        if (properties.isSslEnabled()) {
            builder.sslWithDefaultConfig();
        }
        if (properties.isWebSocketEnabled()) {
            throw new IllegalStateException("当前 lkl-mqtt5-spring-boot-starter 使用 TCP 精简依赖，"
                    + "未引入 hivemq-mqtt-client-websocket。当前 EMQX 地址为 TCP 1883，"
                    + "请保持 lkl.iot.mqtt5.web-socket-enabled=false；后续确实需要 WebSocket 时，再单独引入可用版本的 WebSocket 模块。");
        }
        if (properties.isAutoReconnect()) {
            builder.automaticReconnect()
                    .initialDelay(properties.getReconnectInitialDelaySeconds(), TimeUnit.SECONDS)
                    .maxDelay(properties.getReconnectMaxDelaySeconds(), TimeUnit.SECONDS)
                    .applyAutomaticReconnect();
        }
        return builder.useMqttVersion5().buildAsync();
    }

    private String requireText(String value, String propertyName) {
        if (value == null || value.trim().isEmpty()) {
            throw new IllegalArgumentException(propertyName + "不能为空");
        }
        return value.trim();
    }
}
