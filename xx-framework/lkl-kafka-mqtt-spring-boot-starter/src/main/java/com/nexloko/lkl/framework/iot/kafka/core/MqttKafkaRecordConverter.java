package com.nexloko.lkl.framework.iot.kafka.core;

import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * MQTT-Kafka 标准消息 JSON 转换器。
 */
public final class MqttKafkaRecordConverter {

    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();

    private MqttKafkaRecordConverter() {
    }

    public static String toJson(MqttKafkaRecord record) {
        try {
            return OBJECT_MAPPER.writeValueAsString(record);
        } catch (Exception ex) {
            throw new IllegalStateException("MQTT-Kafka消息序列化失败", ex);
        }
    }

    /**
     * 反序列化 Kafka 消息。兼容非 JSON 的历史消息，历史消息将作为 payload 文本处理。
     */
    public static MqttKafkaRecord fromJsonOrPayload(String value) {
        if (value == null || value.trim().isEmpty()) {
            return new MqttKafkaRecord();
        }
        String trimmed = value.trim();
        if (trimmed.startsWith("{")) {
            try {
                return OBJECT_MAPPER.readValue(trimmed, MqttKafkaRecord.class);
            } catch (Exception ex) {
                throw new IllegalArgumentException("MQTT-Kafka消息JSON解析失败: " + trimmed, ex);
            }
        }
        MqttKafkaRecord record = new MqttKafkaRecord();
        record.setPayload(value);
        return record;
    }
}
