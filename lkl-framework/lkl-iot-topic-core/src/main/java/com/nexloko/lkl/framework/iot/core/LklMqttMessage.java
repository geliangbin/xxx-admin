package com.nexloko.lkl.framework.iot.core;

import com.nexloko.lkl.framework.iot.core.util.LklHexUtils;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * MQTT 收到的消息。
 *
 * <p>业务 Payload 按 byte[] 透传。调试或写入 Kafka 时优先使用 {@link #getPayloadAsHex()}，
 * 只有明确知道载荷是文本时才使用 {@link #getPayloadAsString()}。</p>
 */
public class LklMqttMessage {

    private final String topic;
    private final byte[] payload;
    private final int qos;
    private final boolean retained;
    private final MqttProtocolVersion protocolVersion;
    private final Instant receivedAt;
    private final Map<String, String> userProperties;
    private final LklMqttTopicInfo topicInfo;

    public LklMqttMessage(String topic, byte[] payload, int qos, boolean retained,
                          MqttProtocolVersion protocolVersion, Map<String, String> userProperties) {
        this.topic = topic;
        this.payload = payload == null ? new byte[0] : Arrays.copyOf(payload, payload.length);
        this.qos = qos;
        this.retained = retained;
        this.protocolVersion = protocolVersion;
        this.receivedAt = Instant.now();
        this.userProperties = userProperties == null ? Collections.emptyMap() : new LinkedHashMap<>(userProperties);
        this.topicInfo = LklMqttTopicParser.tryParse(topic).orElse(null);
    }

    public String getTopic() {
        return topic;
    }

    public byte[] getPayload() {
        return Arrays.copyOf(payload, payload.length);
    }

    public String getPayloadAsString() {
        return new String(payload, StandardCharsets.UTF_8);
    }

    public String getPayloadAsHex() {
        return LklHexUtils.toHex(payload);
    }

    public int getPayloadLength() {
        return payload.length;
    }

    public int getQos() {
        return qos;
    }

    public boolean isRetained() {
        return retained;
    }

    public MqttProtocolVersion getProtocolVersion() {
        return protocolVersion;
    }

    public Instant getReceivedAt() {
        return receivedAt;
    }

    public Map<String, String> getUserProperties() {
        return Collections.unmodifiableMap(userProperties);
    }

    public LklMqttTopicInfo getTopicInfo() {
        return topicInfo;
    }

    public String getProductKey() {
        return topicInfo == null ? null : topicInfo.getProductKey();
    }

    public String getDeviceMac() {
        return topicInfo == null ? null : topicInfo.getDeviceMac();
    }
}
