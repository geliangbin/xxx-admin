package com.nexloko.lkl.framework.iot.mqtt5.config;

import com.nexloko.lkl.framework.iot.core.LklMqttSubscription;
import com.nexloko.lkl.framework.iot.core.LklMqttTopicBuilder;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.ArrayList;
import java.util.List;

/**
 * MQTT 5.0 客户端配置。
 */
@ConfigurationProperties(prefix = "lkl.iot.mqtt5")
public class LklMqtt5Properties {

    /** 是否启用 MQTT5 客户端；必须显式配置 true 才会连接 Broker。 */
    private boolean enabled = false;
    private String clientId;
    private String host = "127.0.0.1";
    private int port = 1883;
    private String username;
    private String password;
    private int keepAliveSeconds = 60;
    private boolean cleanStart = false;
    private long sessionExpiryIntervalSeconds = 86400;
    private int receiveMaximum = 128;
    private int maximumPacketSize = 1048576;
    private int topicAliasMaximum = 32;
    private boolean sslEnabled = false;
    private boolean webSocketEnabled = false;
    private String webSocketServerPath = "/mqtt";
    private String webSocketSubprotocol = "mqtt";
    private boolean autoReconnect = true;
    private int reconnectInitialDelaySeconds = 1;
    private int reconnectMaxDelaySeconds = 30;
    /** 自动重连成功后是否主动重新订阅配置中的默认 Topic，防止 Broker 会话丢失后订阅失效。 */
    private boolean resubscribeOnReconnect = true;
    private Proxy proxy = new Proxy();
    private List<LklMqttSubscription> subscriptions = new ArrayList<>();
    private Will will = new Will();

    /** 代理传输配置。 */
    public static class Proxy {
        private boolean enabled = false;
        /** HTTP、SOCKS_4、SOCKS_5。 */
        private String protocol = "HTTP";
        private String host;
        private int port = 8080;
        private String username;
        private String password;
        private long handshakeTimeoutMillis = 10000;

        public boolean isEnabled() {
            return enabled;
        }

        public void setEnabled(boolean enabled) {
            this.enabled = enabled;
        }

        public String getProtocol() {
            return protocol;
        }

        public void setProtocol(String protocol) {
            this.protocol = protocol;
        }

        public String getHost() {
            return host;
        }

        public void setHost(String host) {
            this.host = host;
        }

        public int getPort() {
            return port;
        }

        public void setPort(int port) {
            this.port = port;
        }

        public String getUsername() {
            return username;
        }

        public void setUsername(String username) {
            this.username = username;
        }

        public String getPassword() {
            return password;
        }

        public void setPassword(String password) {
            this.password = password;
        }

        public long getHandshakeTimeoutMillis() {
            return handshakeTimeoutMillis;
        }

        public void setHandshakeTimeoutMillis(long handshakeTimeoutMillis) {
            this.handshakeTimeoutMillis = handshakeTimeoutMillis;
        }
    }

    /** 遗嘱配置。 */
    public static class Will {
        private boolean enabled = false;
        private String productKey;
        private String deviceMac;
        private String topic;
        private String payloadHex;
        private int qos = 1;
        private boolean retained = false;
        private long delaySeconds = 0;

        public boolean isEnabled() {
            return enabled;
        }

        public void setEnabled(boolean enabled) {
            this.enabled = enabled;
        }

        public String getProductKey() {
            return productKey;
        }

        public void setProductKey(String productKey) {
            this.productKey = productKey;
        }

        public String getDeviceMac() {
            return deviceMac;
        }

        public void setDeviceMac(String deviceMac) {
            this.deviceMac = deviceMac;
        }

        public String getTopic() {
            return topic;
        }

        public void setTopic(String topic) {
            this.topic = topic;
        }

        public String getPayloadHex() {
            return payloadHex;
        }

        public void setPayloadHex(String payloadHex) {
            this.payloadHex = payloadHex;
        }

        public int getQos() {
            return qos;
        }

        public void setQos(int qos) {
            this.qos = qos;
        }

        public boolean isRetained() {
            return retained;
        }

        public void setRetained(boolean retained) {
            this.retained = retained;
        }

        public long getDelaySeconds() {
            return delaySeconds;
        }

        public void setDelaySeconds(long delaySeconds) {
            this.delaySeconds = delaySeconds;
        }

        public String resolveTopic() {
            if (topic != null && !topic.trim().isEmpty()) {
                return topic.trim();
            }
            if (productKey != null && !productKey.trim().isEmpty()
                    && deviceMac != null && !deviceMac.trim().isEmpty()) {
                return LklMqttTopicBuilder.event(productKey, deviceMac);
            }
            return null;
        }
    }

    public boolean isEnabled() { return enabled; }
    public void setEnabled(boolean enabled) { this.enabled = enabled; }
    public String getClientId() { return clientId; }
    public void setClientId(String clientId) { this.clientId = clientId; }
    public String getHost() { return host; }
    public void setHost(String host) { this.host = host; }
    public int getPort() { return port; }
    public void setPort(int port) { this.port = port; }
    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }
    public String getPassword() { return password; }
    public void setPassword(String password) { this.password = password; }
    public int getKeepAliveSeconds() { return keepAliveSeconds; }
    public void setKeepAliveSeconds(int keepAliveSeconds) { this.keepAliveSeconds = keepAliveSeconds; }
    public boolean isCleanStart() { return cleanStart; }
    public void setCleanStart(boolean cleanStart) { this.cleanStart = cleanStart; }
    public long getSessionExpiryIntervalSeconds() { return sessionExpiryIntervalSeconds; }
    public void setSessionExpiryIntervalSeconds(long sessionExpiryIntervalSeconds) { this.sessionExpiryIntervalSeconds = sessionExpiryIntervalSeconds; }
    public int getReceiveMaximum() { return receiveMaximum; }
    public void setReceiveMaximum(int receiveMaximum) { this.receiveMaximum = receiveMaximum; }
    public int getMaximumPacketSize() { return maximumPacketSize; }
    public void setMaximumPacketSize(int maximumPacketSize) { this.maximumPacketSize = maximumPacketSize; }
    public int getTopicAliasMaximum() { return topicAliasMaximum; }
    public void setTopicAliasMaximum(int topicAliasMaximum) { this.topicAliasMaximum = topicAliasMaximum; }
    public boolean isSslEnabled() { return sslEnabled; }
    public void setSslEnabled(boolean sslEnabled) { this.sslEnabled = sslEnabled; }
    public boolean isWebSocketEnabled() { return webSocketEnabled; }
    public void setWebSocketEnabled(boolean webSocketEnabled) { this.webSocketEnabled = webSocketEnabled; }
    public String getWebSocketServerPath() { return webSocketServerPath; }
    public void setWebSocketServerPath(String webSocketServerPath) { this.webSocketServerPath = webSocketServerPath; }
    public String getWebSocketSubprotocol() { return webSocketSubprotocol; }
    public void setWebSocketSubprotocol(String webSocketSubprotocol) { this.webSocketSubprotocol = webSocketSubprotocol; }
    public boolean isAutoReconnect() { return autoReconnect; }
    public void setAutoReconnect(boolean autoReconnect) { this.autoReconnect = autoReconnect; }
    public int getReconnectInitialDelaySeconds() { return reconnectInitialDelaySeconds; }
    public void setReconnectInitialDelaySeconds(int reconnectInitialDelaySeconds) { this.reconnectInitialDelaySeconds = reconnectInitialDelaySeconds; }
    public int getReconnectMaxDelaySeconds() { return reconnectMaxDelaySeconds; }
    public void setReconnectMaxDelaySeconds(int reconnectMaxDelaySeconds) { this.reconnectMaxDelaySeconds = reconnectMaxDelaySeconds; }
    public boolean isResubscribeOnReconnect() { return resubscribeOnReconnect; }
    public void setResubscribeOnReconnect(boolean resubscribeOnReconnect) { this.resubscribeOnReconnect = resubscribeOnReconnect; }
    public Proxy getProxy() { return proxy; }
    public void setProxy(Proxy proxy) { this.proxy = proxy == null ? new Proxy() : proxy; }
    public List<LklMqttSubscription> getSubscriptions() { return subscriptions; }
    public void setSubscriptions(List<LklMqttSubscription> subscriptions) { this.subscriptions = subscriptions == null ? new ArrayList<>() : subscriptions; }
    public Will getWill() { return will; }
    public void setWill(Will will) { this.will = will == null ? new Will() : will; }
}
