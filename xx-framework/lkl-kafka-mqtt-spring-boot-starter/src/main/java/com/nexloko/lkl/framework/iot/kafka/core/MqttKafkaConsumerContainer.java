package com.nexloko.lkl.framework.iot.kafka.core;

import com.nexloko.lkl.framework.iot.kafka.config.LklMqttKafkaProperties;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.consumer.ConsumerRecords;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.SmartLifecycle;

import java.time.Duration;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Kafka 消费容器，用于消费下行命令并交给 Handler 转 MQTT。
 */
public class MqttKafkaConsumerContainer implements SmartLifecycle {

    private static final Logger log = LoggerFactory.getLogger(MqttKafkaConsumerContainer.class);

    private final KafkaConsumer<String, String> consumer;
    private final LklMqttKafkaProperties properties;
    private final List<MqttKafkaRecordHandler> handlers;
    private final MqttKafkaTemplate kafkaTemplate;
    private final AtomicBoolean running = new AtomicBoolean(false);
    private ExecutorService executor;

    public MqttKafkaConsumerContainer(KafkaConsumer<String, String> consumer,
                                      LklMqttKafkaProperties properties,
                                      List<MqttKafkaRecordHandler> handlers,
                                      MqttKafkaTemplate kafkaTemplate) {
        this.consumer = consumer;
        this.properties = properties;
        this.handlers = handlers == null ? Collections.emptyList() : handlers;
        this.kafkaTemplate = kafkaTemplate;
    }

    @Override
    public void start() {
        if (!properties.getConsumer().isEnabled()) {
            log.info("【Kafka MQTT消费者未启用】lkl.iot.kafka.consumer.enabled=false");
            return;
        }
        if (!running.compareAndSet(false, true)) {
            return;
        }
        List<String> topics = properties.getConsumer().getSubscribeTopics();
        if (topics == null || topics.isEmpty()) {
            topics = Collections.singletonList(properties.getTopics().getCommandDown());
        }
        topics.removeIf(topic -> topic == null || topic.trim().isEmpty());
        if (topics.isEmpty()) {
            topics = Collections.singletonList(properties.getTopics().getCommandDown());
        }
        consumer.subscribe(topics);
        executor = Executors.newSingleThreadExecutor(r -> new Thread(r, "lkl-mqtt-kafka-consumer"));
        executor.submit(this::pollLoop);
        log.info("【Kafka MQTT消费者启动】topics={}, groupId={}", topics, properties.getConsumer().getGroupId());
    }

    private void pollLoop() {
        while (running.get()) {
            try {
                ConsumerRecords<String, String> records = consumer.poll(
                        Duration.ofMillis(properties.getConsumer().getPollTimeoutMs()));
                for (ConsumerRecord<String, String> record : records) {
                    dispatch(record);
                }
                if (!properties.getConsumer().isEnableAutoCommit() && !records.isEmpty()) {
                    consumer.commitSync();
                }
            } catch (org.apache.kafka.common.errors.WakeupException ignored) {
                // stop() 会调用 wakeup()，这是正常退出信号。
            } catch (Exception ex) {
                log.error("【Kafka MQTT消费异常】", ex);
            }
        }
    }

    private void dispatch(ConsumerRecord<String, String> consumerRecord) {
        MqttKafkaRecord record = MqttKafkaRecordConverter.fromJsonOrPayload(consumerRecord.value());
        record.setKafkaTopic(consumerRecord.topic());
        record.setKey(record.getKey() == null ? consumerRecord.key() : record.getKey());
        record.setTimestamp(consumerRecord.timestamp());

        boolean matched = false;
        for (MqttKafkaRecordHandler handler : handlers) {
            try {
                if (handler.supports(record)) {
                    matched = true;
                    handler.handle(record);
                }
            } catch (Exception ex) {
                if (!publishDlt(consumerRecord, ex)) {
                    throw new IllegalStateException("Kafka MQTT消息处理失败且DLT写入失败，offset不提交，等待下次重试", ex);
                }
            }
        }
        if (!matched) {
            log.warn("【Kafka MQTT消息未匹配处理器】topic={}, key={}, value={}",
                    consumerRecord.topic(), consumerRecord.key(), consumerRecord.value());
        }
    }

    private boolean publishDlt(ConsumerRecord<String, String> consumerRecord, Exception ex) {
        MqttKafkaRecord deadLetter = new MqttKafkaRecord();
        deadLetter.setKafkaTopic(properties.getTopics().getDeadLetter());
        deadLetter.setKey(consumerRecord.key());
        deadLetter.setPayload(consumerRecord.value());
        deadLetter.getHeaders().put("error", ex.getClass().getName() + ":" + ex.getMessage());
        try {
            kafkaTemplate.send(deadLetter).join();
            log.warn("【Kafka MQTT消息已写入DLT】sourceTopic={}, key={}, dltTopic={}",
                    consumerRecord.topic(), consumerRecord.key(), properties.getTopics().getDeadLetter());
            return true;
        } catch (Exception dltEx) {
            log.error("【Kafka MQTT消息写入DLT失败】sourceTopic={}, key={}, dltTopic={}",
                    consumerRecord.topic(), consumerRecord.key(), properties.getTopics().getDeadLetter(), dltEx);
            return false;
        }
    }

    @Override
    public void stop() {
        running.set(false);
        try {
            consumer.wakeup();
        } catch (Exception ignored) {
            // ignore
        }
        if (executor != null) {
            executor.shutdown();
            try {
                if (!executor.awaitTermination(5, TimeUnit.SECONDS)) {
                    executor.shutdownNow();
                }
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
                executor.shutdownNow();
            }
        }
        try {
            consumer.close(Duration.ofSeconds(5));
        } catch (Exception ex) {
            log.warn("【Kafka MQTT消费者关闭异常】groupId={}", properties.getConsumer().getGroupId(), ex);
        }
        log.info("【Kafka MQTT消费者停止】groupId={}", properties.getConsumer().getGroupId());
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
        return Integer.MAX_VALUE - 1500;
    }
}
