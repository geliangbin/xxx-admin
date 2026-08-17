package com.nexloko.lkl.framework.iot.kafka.core;

import java.util.concurrent.CompletableFuture;

public interface MqttKafkaTemplate {
    CompletableFuture<Void> send(MqttKafkaRecord record);
    CompletableFuture<Void> send(String topic, String key, String value);
}
