package com.nexloko.lkl.framework.iot.mqtt5.core;

import com.nexloko.lkl.framework.iot.mqtt5.config.LklMqtt5Properties;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

/**
 * MQTT5 后台服务客户端连接状态。
 *
 * <p>这里描述的是 lkl-server 自己到 EMQX 的连接，不是网关/门锁设备在 EMQX 客户端列表中的在线状态。</p>
 */
public class   LklMqtt5ConnectionState {

    private final LklMqtt5Properties properties;
    private final AtomicBoolean ready;
    private final AtomicBoolean transportConnected = new AtomicBoolean(false);
    private final AtomicReference<String> phase = new AtomicReference<>("CREATED");
    private final AtomicReference<String> lastErrorType = new AtomicReference<>();
    private final AtomicReference<String> lastErrorMessage = new AtomicReference<>();
    private final AtomicReference<Instant> lastConnectAttemptTime = new AtomicReference<>();
    private final AtomicReference<Instant> lastTransportConnectedTime = new AtomicReference<>();
    private final AtomicReference<Instant> lastReadyTime = new AtomicReference<>();
    private final AtomicReference<Instant> lastDisconnectedTime = new AtomicReference<>();

    public LklMqtt5ConnectionState(LklMqtt5Properties properties, AtomicBoolean ready) {
        this.properties = properties;
        this.ready = ready;
    }

    public void markConnecting() {
        ready.set(false);
        phase.set("CONNECTING");
        lastConnectAttemptTime.set(Instant.now());
    }

    public void markTransportConnected() {
        transportConnected.set(true);
        ready.set(false);
        phase.set("CONNECTED_WAITING_SUBSCRIPTIONS");
        lastTransportConnectedTime.set(Instant.now());
        clearLastError();
    }

    public void markReady() {
        transportConnected.set(true);
        ready.set(true);
        phase.set("READY");
        lastReadyTime.set(Instant.now());
        clearLastError();
    }

    public void markSubscriptionFailed(Throwable throwable) {
        ready.set(false);
        phase.set("SUBSCRIPTION_FAILED");
        rememberError(throwable);
    }

    public void markDisconnected(Throwable throwable) {
        transportConnected.set(false);
        ready.set(false);
        phase.set("DISCONNECTED");
        lastDisconnectedTime.set(Instant.now());
        rememberError(throwable);
    }

    public void markConnectFailed(Throwable throwable) {
        transportConnected.set(false);
        ready.set(false);
        phase.set("CONNECT_FAILED");
        lastDisconnectedTime.set(Instant.now());
        rememberError(throwable);
    }

    public boolean isReady() {
        return ready.get();
    }

    public boolean isTransportConnected() {
        return transportConnected.get();
    }

    public String notReadyMessage(String operation, String target) {
        StringBuilder message = new StringBuilder(256)
                .append("后台MQTT5服务客户端未READY，禁止").append(operation)
                .append(": clientId=").append(properties.getClientId())
                .append(", broker=").append(properties.getHost()).append(':').append(properties.getPort())
                .append(", phase=").append(phase.get())
                .append(", transportConnected=").append(transportConnected.get());
        if (target != null && !target.trim().isEmpty()) {
            message.append(", target=").append(target.trim());
        }
        String error = lastErrorMessage.get();
        if (error != null && !error.isEmpty()) {
            message.append(", lastError=").append(error);
        }
        message.append("。注意：EMQX中网关设备显示已连接，不代表lkl-server这个后台MQTT客户端已连接；二者是两个独立客户端。");
        return message.toString();
    }

    public Map<String, Object> diagnostics() {
        Map<String, Object> values = new LinkedHashMap<>();
        values.put("scope", "LKL_SERVER_MQTT_CLIENT");
        values.put("clientId", properties.getClientId());
        values.put("usernameConfigured", properties.getUsername() != null && !properties.getUsername().trim().isEmpty());
        values.put("brokerHost", properties.getHost());
        values.put("brokerPort", properties.getPort());
        values.put("phase", phase.get());
        values.put("transportConnected", transportConnected.get());
        values.put("ready", ready.get());
        values.put("lastErrorType", lastErrorType.get());
        values.put("lastErrorMessage", lastErrorMessage.get());
        values.put("lastConnectAttemptTime", toString(lastConnectAttemptTime.get()));
        values.put("lastTransportConnectedTime", toString(lastTransportConnectedTime.get()));
        values.put("lastReadyTime", toString(lastReadyTime.get()));
        values.put("lastDisconnectedTime", toString(lastDisconnectedTime.get()));
        values.put("passwordConfigured", properties.getPassword() != null && !properties.getPassword().isEmpty());
        values.put("note", "这里是lkl-server到EMQX的连接状态，不是网关设备在线状态");
        return values;
    }

    private void clearLastError() {
        lastErrorType.set(null);
        lastErrorMessage.set(null);
    }

    private void rememberError(Throwable throwable) {
        Throwable cause = unwrap(throwable);
        if (cause == null) {
            lastErrorType.set(null);
            lastErrorMessage.set(null);
            return;
        }
        lastErrorType.set(cause.getClass().getName());
        lastErrorMessage.set(cause.getMessage());
    }

    private Throwable unwrap(Throwable throwable) {
        Throwable current = throwable;
        int guard = 0;
        while (current != null && current.getCause() != null && current.getCause() != current && guard++ < 8) {
            current = current.getCause();
        }
        return current;
    }

    private String toString(Instant instant) {
        return instant == null ? null : instant.toString();
    }
}
