package com.nexloko.lkl.framework.iot.kafka.core;

import org.apache.kafka.clients.producer.Callback;
import org.apache.kafka.clients.producer.KafkaProducer;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.common.header.internals.RecordHeader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

/**
 * Kafka 发送模板默认实现。
 */
public class DefaultMqttKafkaTemplate implements MqttKafkaTemplate {

    private static final Logger log = LoggerFactory.getLogger(DefaultMqttKafkaTemplate.class);

    private final KafkaProducer<String, String> producer;

    public DefaultMqttKafkaTemplate(KafkaProducer<String, String> producer) {
        this.producer = producer;
    }

    @Override
    public CompletableFuture<Void> send(MqttKafkaRecord record) {
        if (record == null) {
            return failed("Kafka记录不能为空");
        }
        if (!hasText(record.getKafkaTopic())) {
            return failed("Kafka topic不能为空");
        }
        String value = MqttKafkaRecordConverter.toJson(record);
        ProducerRecord<String, String> producerRecord = new ProducerRecord<>(record.getKafkaTopic().trim(), record.getKey(), value);
        if (record.getHeaders() != null) {
            for (Map.Entry<String, String> entry : record.getHeaders().entrySet()) {
                producerRecord.headers().add(new RecordHeader(entry.getKey(),
                        entry.getValue() == null ? new byte[0] : entry.getValue().getBytes(StandardCharsets.UTF_8)));
            }
        }
        return sendRecord(producerRecord);
    }

    @Override
    public CompletableFuture<Void> send(String topic, String key, String value) {
        if (!hasText(topic)) {
            return failed("Kafka topic不能为空");
        }
        return sendRecord(new ProducerRecord<>(topic.trim(), key, value));
    }

    private CompletableFuture<Void> sendRecord(ProducerRecord<String, String> producerRecord) {
        CompletableFuture<Void> future = new CompletableFuture<>();
        Callback callback = (metadata, exception) -> {
            if (exception != null) {
                log.error("【Kafka发送失败】topic={}, key={}", producerRecord.topic(), producerRecord.key(), exception);
                future.completeExceptionally(exception);
            } else {
                log.debug("【Kafka发送成功】topic={}, partition={}, offset={}, key={}",
                        metadata.topic(), metadata.partition(), metadata.offset(), producerRecord.key());
                future.complete(null);
            }
        };
        producer.send(producerRecord, callback);
        return future;
    }

    private boolean hasText(String value) {
        return value != null && !value.trim().isEmpty();
    }

    private CompletableFuture<Void> failed(String message) {
        CompletableFuture<Void> future = new CompletableFuture<>();
        future.completeExceptionally(new IllegalArgumentException(message));
        return future;
    }
}
