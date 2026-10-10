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
import com.nexloko.lkl.framework.iot.core.util.LklMqttPayloadLogSanitizer;
import com.nexloko.lkl.framework.iot.mqtt5.config.LklMqtt5Properties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.SmartLifecycle;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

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
    private final LklMqtt5ConnectionState connectionState;
    private final List<LklMqttConnectionListener> listeners;
    private final AtomicBoolean running = new AtomicBoolean(false);
    private final AtomicBoolean publishCallbackRegistered = new AtomicBoolean(false);
    // Defensive watchdog: does NOT compete with HiveMQ's active automatic-reconnect state.
    // It reconnects only if the library has reached a terminal DISCONNECTED state.
    private static final long RECOVERY_CHECK_SECONDS = 30;
    private static final long TERMINAL_DISCONNECTED_GRACE_NANOS = TimeUnit.MINUTES.toNanos(2);
    private final ScheduledExecutorService recoveryExecutor = Executors.newSingleThreadScheduledExecutor(
            new MqttRecoveryThreadFactory());
    private final AtomicBoolean recoveryScheduled = new AtomicBoolean(false);
    private final AtomicBoolean manualRecoveryInFlight = new AtomicBoolean(false);
    private final AtomicLong terminalDisconnectedSinceNanos = new AtomicLong(0L);
    private final ThreadPoolExecutor businessExecutor = new ThreadPoolExecutor(
            2, 8, 60L, TimeUnit.SECONDS,
            new ArrayBlockingQueue<>(2048), new MqttBusinessThreadFactory(),
            new ThreadPoolExecutor.CallerRunsPolicy());

    public LklMqtt5LifecycleManager(Mqtt5AsyncClient client,
                                    LklMqtt5Properties properties,
                                    LklMqttTemplate template,
                                    LklMqttMessageDispatcher dispatcher,
                                    LklMqtt5ConnectionState connectionState,
                                    List<LklMqttConnectionListener> listeners) {
        this.client = client;
        this.properties = properties;
        this.template = template;
        this.dispatcher = dispatcher;
        this.connectionState = connectionState;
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
        startRecoveryWatchdog();
        connectionState.markConnecting();

        log.info("【MQTT5开始连接】clientId={}, broker={}:{}, cleanStart={}, keepAlive={}s, sessionExpiry={}s",
                properties.getClientId(), properties.getHost(), properties.getPort(),
                properties.isCleanStart(), properties.getKeepAliveSeconds(),
                properties.getSessionExpiryIntervalSeconds());

        connect().thenRun(() -> log.info("【MQTT5连接请求完成】clientId={}", properties.getClientId()))
                .exceptionally(ex -> {
                    // 开启 automaticReconnect 时，首次 CONNECT 失败后 HiveMQ Client 仍会继续重试。
                    // 此时 SmartLifecycle 仍应保持 running=true，否则应用停机时 stop() 不会主动断开客户端。
                    if (!properties.isAutoReconnect()) {
                        running.set(false);
                    }
                    if (!connectionState.isTransportConnected()) {
                        connectionState.markConnectFailed(ex);
                    }
                    listeners.forEach(listener -> {
                        try {
                            listener.onConnectFailed(properties.getClientId(), ex);
                        } catch (Exception listenerFailure) {
                            log.error("【MQTT5连接失败监听器异常】clientId={}", properties.getClientId(), listenerFailure);
                        }
                    });
                    log.error("【MQTT5连接失败】clientId={}, broker={}:{}, autoReconnect={}，diagnostics={}",
                            properties.getClientId(), properties.getHost(), properties.getPort(),
                            properties.isAutoReconnect(), connectionState.diagnostics(), ex);
                    return null;
                });
    }

    /**
     * Monitoring is a safety net, not a second competing reconnect implementation.
     * HiveMQ handles normal outages with automaticReconnect and exponential backoff.
     */
    private void startRecoveryWatchdog() {
        if (!recoveryScheduled.compareAndSet(false, true)) {
            return;
        }
        recoveryExecutor.scheduleWithFixedDelay(() -> {
            try {
                inspectConnectionState();
            } catch (Throwable error) {
                // A single unexpected failure must not kill the scheduled watchdog.
                log.error("【MQTT5恢复巡检异常】clientId={}", properties.getClientId(), error);
            }
        }, RECOVERY_CHECK_SECONDS, RECOVERY_CHECK_SECONDS, TimeUnit.SECONDS);
    }

    private void inspectConnectionState() {
        if (!running.get()) {
            return;
        }
        String clientState = String.valueOf(client.getState());
        if (connectionState.isReady() || !"DISCONNECTED".equals(clientState)) {
            terminalDisconnectedSinceNanos.set(0L);
            if (!connectionState.isReady()) {
                log.warn("【MQTT5恢复巡检】clientId={}, clientState={}, phase={}，等待自动重连或必需订阅",
                        properties.getClientId(), clientState, connectionState.diagnostics().get("phase"));
            }
            return;
        }
        long now = System.nanoTime();
        long since = terminalDisconnectedSinceNanos.get();
        if (since == 0L) {
            terminalDisconnectedSinceNanos.compareAndSet(0L, now);
            return;
        }
        if (now - since < TERMINAL_DISCONNECTED_GRACE_NANOS ||
                !manualRecoveryInFlight.compareAndSet(false, true)) {
            return;
        }
        // Re-check immediately before connecting. Do not collide with library-managed backoff.
        if (!running.get() || !"DISCONNECTED".equals(String.valueOf(client.getState()))) {
            manualRecoveryInFlight.set(false);
            return;
        }
        terminalDisconnectedSinceNanos.set(now);
        connectionState.markConnecting();
        log.error("【MQTT5终止态自愈】clientId={}, broker={}:{}, clientState=DISCONNECTED，尝试重新建立连接",
                properties.getClientId(), properties.getHost(), properties.getPort());
        try {
            connect().whenComplete((ack, failure) -> {
                manualRecoveryInFlight.set(false);
                if (failure != null) {
                    if (!connectionState.isTransportConnected() && running.get()) {
                        connectionState.markConnectFailed(failure);
                    }
                    log.error("【MQTT5终止态自愈失败】clientId={}，后续继续巡检", properties.getClientId(), failure);
                } else {
                    log.info("【MQTT5终止态自愈连接成功】clientId={}，等待订阅READY", properties.getClientId());
                }
            });
        } catch (Exception error) {
            manualRecoveryInFlight.set(false);
            log.error("【MQTT5终止态自愈启动失败】clientId={}", properties.getClientId(), error);
        }
    }

    private void registerPublishCallback() {
        if (!publishCallbackRegistered.compareAndSet(false, true)) {
            log.warn("【MQTT5全局接收回调已注册，跳过重复注册】clientId={}", properties.getClientId());
            return;
        }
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
                    message.getPayloadLength(), LklMqttPayloadLogSanitizer.safeHex(message.getPayload(), 120));
            // HiveMQ 网络回调线程只做轻量封装；数据库/业务处理进入有界线程池。
            // 队列满时 CallerRunsPolicy 形成背压，而不是静默丢消息。
            businessExecutor.execute(() -> dispatcher.dispatch(message));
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

        // Simple authentication belongs to the Mqtt5Client defaults (ClientFactory).
        // Keep CONNECT options limited to per-session settings so reconnect retains auth.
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
            recoveryExecutor.shutdownNow();
            businessExecutor.shutdown();
            try {
                if (!businessExecutor.awaitTermination(10, TimeUnit.SECONDS)) {
                    log.warn("【MQTT5业务线程池停止超时】剩余任务={}", businessExecutor.getQueue().size());
                    businessExecutor.shutdownNow();
                }
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
                businessExecutor.shutdownNow();
            }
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

    private byte[] resolveWillPayload() {
        String hex = properties.getWill().getPayloadHex();
        return hex == null || hex.trim().isEmpty() ? new byte[0] : LklHexUtils.fromHex(hex);
    }

    private MqttQos toQos(int qos) {
        switch (qos) {
            case 0: return MqttQos.AT_MOST_ONCE;
            case 1: return MqttQos.AT_LEAST_ONCE;
            case 2: return MqttQos.EXACTLY_ONCE;
            default: throw new IllegalArgumentException("MQTT QoS只允许0/1/2，实际=" + qos);
        }
    }

    private static final class MqttRecoveryThreadFactory implements ThreadFactory {
        @Override
        public Thread newThread(Runnable runnable) {
            Thread thread = new Thread(runnable, "lkl-mqtt5-recovery-watchdog");
            thread.setDaemon(true);
            return thread;
        }
    }

    private static final class MqttBusinessThreadFactory implements ThreadFactory {
        private final AtomicInteger sequence = new AtomicInteger();
        @Override
        public Thread newThread(Runnable runnable) {
            Thread thread = new Thread(runnable, "lkl-mqtt5-business-" + sequence.incrementAndGet());
            thread.setDaemon(true);
            return thread;
        }
    }
}
