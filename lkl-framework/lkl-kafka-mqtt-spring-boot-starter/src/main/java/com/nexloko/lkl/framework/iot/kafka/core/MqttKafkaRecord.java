package com.nexloko.lkl.framework.iot.kafka.core;

import com.nexloko.lkl.framework.iot.core.util.LklHexUtils;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * MQTT 与 Kafka 之间的标准消息模型。
 *
 * <p>payloadHex 用于保存原始 byte[]，避免二进制被 UTF-8 字符串破坏。</p>
 */
public class MqttKafkaRecord {

    private String kafkaTopic;
    private String key;
    private String mqttTopic;
    private String productKey;
    private String deviceMac;
    private String thingPath;
    private String payload;
    private String payloadHex;
    private int mqttQos = 1;
    private boolean retained;
    private long timestamp = Instant.now().toEpochMilli();
    private Map<String, String> headers = new LinkedHashMap<>();

    public String getKafkaTopic() {
        return kafkaTopic;
    }

    public void setKafkaTopic(String kafkaTopic) {
        this.kafkaTopic = kafkaTopic;
    }

    public String getKey() {
        return key;
    }

    public void setKey(String key) {
        this.key = key;
    }

    public String getMqttTopic() {
        return mqttTopic;
    }

    public void setMqttTopic(String mqttTopic) {
        this.mqttTopic = mqttTopic;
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

    public String getThingPath() {
        return thingPath;
    }

    public void setThingPath(String thingPath) {
        this.thingPath = thingPath;
    }

    public String getPayload() {
        return payload;
    }

    public void setPayload(String payload) {
        this.payload = payload;
    }

    public String getPayloadHex() {
        return payloadHex;
    }

    public void setPayloadHex(String payloadHex) {
        this.payloadHex = payloadHex;
    }

    public int getMqttQos() {
        return mqttQos;
    }

    public void setMqttQos(int mqttQos) {
        this.mqttQos = mqttQos;
    }

    public boolean isRetained() {
        return retained;
    }

    public void setRetained(boolean retained) {
        this.retained = retained;
    }

    public long getTimestamp() {
        return timestamp;
    }

    public void setTimestamp(long timestamp) {
        this.timestamp = timestamp;
    }

    public Map<String, String> getHeaders() {
        return headers;
    }

    public void setHeaders(Map<String, String> headers) {
        this.headers = headers == null ? new LinkedHashMap<>() : headers;
    }

    /**
     * 下行时将 Kafka 中保存的 payloadHex 恢复成 MQTT byte[]。
     */
    public byte[] resolvePayloadBytes() {
        if (payloadHex != null && !payloadHex.trim().isEmpty()) {
            return LklHexUtils.fromHex(payloadHex);
        }
        return payload == null ? new byte[0] : payload.getBytes(StandardCharsets.UTF_8);
    }
}
