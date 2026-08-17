package com.nexloko.lkl.framework.iot.core;

import com.nexloko.lkl.framework.iot.core.util.LklHexUtils;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * MQTT 发布请求。
 *
 * <p>业务下行请优先使用 {@link #ofHex(String, String)} 或 {@link #of(String, byte[])},
 * 保证网关收到的是原始 byte[]，不是字符串编码后的内容。</p>
 */
public class LklMqttPublishRequest {

    private String topic;
    private byte[] payload = new byte[0];
    private int qos = 1;
    private boolean retained = false;
    private Duration messageExpiry;
    private String contentType;
    /**
     * MQTT5 Payload Format Indicator。true 表示 UTF-8 文本；false/null 表示未声明或二进制。
     *
     * <p>注意：contentType 不能自动等于 UTF-8。酒店门锁/蓝牙网关链路大量使用 byte[] 透传，
     * 如果错误设置 UTF_8，Broker 与调试工具会把二进制载荷当文本理解。</p>
     */
    private Boolean payloadUtf8;
    private String responseTopic;
    private byte[] correlationData;
    private final Map<String, String> userProperties = new LinkedHashMap<>();

    public static LklMqttPublishRequest of(String topic, String payload) {
        return new LklMqttPublishRequest().topic(topic).payload(payload).payloadUtf8(true);
    }

    public static LklMqttPublishRequest of(String topic, byte[] payload) {
        return new LklMqttPublishRequest().topic(topic).payload(payload);
    }

    public static LklMqttPublishRequest ofHex(String topic, String payloadHex) {
        return new LklMqttPublishRequest().topic(topic).payloadHex(payloadHex);
    }

    public LklMqttPublishRequest topic(String topic) {
        this.topic = topic;
        return this;
    }

    public LklMqttPublishRequest payload(String payload) {
        this.payload = payload == null ? new byte[0] : payload.getBytes(StandardCharsets.UTF_8);
        this.payloadUtf8 = true;
        return this;
    }

    public LklMqttPublishRequest payload(byte[] payload) {
        this.payload = payload == null ? new byte[0] : Arrays.copyOf(payload, payload.length);
        return this;
    }

    public LklMqttPublishRequest payloadHex(String payloadHex) {
        this.payload = LklHexUtils.fromHex(payloadHex);
        this.payloadUtf8 = false;
        return this;
    }

    public LklMqttPublishRequest qos(int qos) {
        this.qos = qos;
        return this;
    }

    public LklMqttPublishRequest retained(boolean retained) {
        this.retained = retained;
        return this;
    }

    public LklMqttPublishRequest messageExpiry(Duration messageExpiry) {
        this.messageExpiry = messageExpiry;
        return this;
    }

    public LklMqttPublishRequest contentType(String contentType) {
        this.contentType = contentType;
        return this;
    }

    public LklMqttPublishRequest payloadUtf8(boolean payloadUtf8) {
        this.payloadUtf8 = payloadUtf8;
        return this;
    }

    public LklMqttPublishRequest responseTopic(String responseTopic) {
        this.responseTopic = responseTopic;
        return this;
    }

    public LklMqttPublishRequest correlationData(byte[] correlationData) {
        this.correlationData = correlationData == null ? null : Arrays.copyOf(correlationData, correlationData.length);
        return this;
    }

    public LklMqttPublishRequest userProperty(String key, String value) {
        if (key != null && value != null) {
            userProperties.put(key, value);
        }
        return this;
    }

    public String getTopic() {
        return topic;
    }

    public byte[] getPayload() {
        return Arrays.copyOf(payload, payload.length);
    }

    public String getPayloadHex() {
        return LklHexUtils.toHex(payload);
    }

    public int getQos() {
        return qos;
    }

    public boolean isRetained() {
        return retained;
    }

    public Duration getMessageExpiry() {
        return messageExpiry;
    }

    public String getContentType() {
        return contentType;
    }

    public Boolean getPayloadUtf8() {
        return payloadUtf8;
    }

    public String getResponseTopic() {
        return responseTopic;
    }

    public byte[] getCorrelationData() {
        return correlationData == null ? null : Arrays.copyOf(correlationData, correlationData.length);
    }

    public Map<String, String> getUserProperties() {
        return userProperties;
    }
}
