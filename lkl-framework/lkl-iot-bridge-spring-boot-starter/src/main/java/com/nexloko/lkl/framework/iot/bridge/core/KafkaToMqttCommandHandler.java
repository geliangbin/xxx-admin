package com.nexloko.lkl.framework.iot.bridge.core;

import com.nexloko.lkl.framework.iot.core.LklMqttPublishRequest;
import com.nexloko.lkl.framework.iot.core.LklMqttTemplate;
import com.nexloko.lkl.framework.iot.kafka.config.LklMqttKafkaProperties;
import com.nexloko.lkl.framework.iot.kafka.core.MqttKafkaRecord;
import com.nexloko.lkl.framework.iot.kafka.core.MqttKafkaRecordHandler;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Kafka 下行命令转 MQTT。
 *
 * <p>Kafka 记录必须携带 mqttTopic，目标 Topic 应为：
 * sys/{productKey}/{gatewayMac}/thing/service。</p>
 */
public class KafkaToMqttCommandHandler implements MqttKafkaRecordHandler {

    private static final Logger log = LoggerFactory.getLogger(KafkaToMqttCommandHandler.class);

    private final LklMqttKafkaProperties kafkaProperties;
    private final LklMqttTemplate mqttTemplate;

    public KafkaToMqttCommandHandler(LklMqttKafkaProperties kafkaProperties, LklMqttTemplate mqttTemplate) {
        this.kafkaProperties = kafkaProperties;
        this.mqttTemplate = mqttTemplate;
    }

    @Override
    public boolean supports(MqttKafkaRecord record) {
        return record != null && kafkaProperties.getTopics().getCommandDown().equals(record.getKafkaTopic());
    }

    @Override
    public void handle(MqttKafkaRecord record) {
        String topic = record.getMqttTopic();
        if (topic == null || topic.trim().isEmpty()) {
            log.warn("【Kafka下行命令缺少mqttTopic】key={}, payloadHex={}", record.getKey(), record.getPayloadHex());
            return;
        }
        byte[] payload = record.resolvePayloadBytes();
        int qos = record.getMqttQos() < 0 || record.getMqttQos() > 2 ? 1 : record.getMqttQos();
        try {
            mqttTemplate.publish(LklMqttPublishRequest.of(topic, payload).qos(qos).retained(record.isRetained()))
                    .thenRun(() -> log.info("【Kafka转MQTT成功】topic={}, key={}, qos={}, payloadBytes={}",
                            topic, record.getKey(), qos, payload.length))
                    .join();
        } catch (Exception ex) {
            log.error("【Kafka转MQTT失败】topic={}, key={}, payloadHex={}",
                    topic, record.getKey(), record.getPayloadHex(), ex);
            throw new IllegalStateException("Kafka下行命令转MQTT失败: topic=" + topic + ", key=" + record.getKey(), ex);
        }
    }
}
