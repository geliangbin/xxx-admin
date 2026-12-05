package com.nexloko.lkl.framework.iot.bridge.core;

import com.nexloko.lkl.framework.iot.core.LklMqttPublishRequest;
import com.nexloko.lkl.framework.iot.core.GatewayMqttPublishAuditRecorder;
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
    private final GatewayMqttPublishAuditRecorder auditRecorder;

    public KafkaToMqttCommandHandler(LklMqttKafkaProperties kafkaProperties, LklMqttTemplate mqttTemplate) {
        this(kafkaProperties, mqttTemplate, null);
    }

    public KafkaToMqttCommandHandler(LklMqttKafkaProperties kafkaProperties, LklMqttTemplate mqttTemplate,
                                     GatewayMqttPublishAuditRecorder auditRecorder) {
        this.kafkaProperties = kafkaProperties;
        this.mqttTemplate = mqttTemplate;
        this.auditRecorder = auditRecorder;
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
        if (auditRecorder == null) {
            throw new IllegalStateException("Kafka-to-MQTT下行缺少GatewayLogCaptureService，禁止发布未审计的网关命令");
        }
        String sourceChannel = record.getHeaders().getOrDefault("sourceChannel", "KAFKA_BRIDGE");
        String sourceReference = record.getHeaders().getOrDefault("sourceReference", record.getKey());
        String auditId = auditRecorder.beforePublish(topic, payload, qos, record.isRetained(),
                sourceChannel, sourceReference, record.getHeaders());
        try {
            mqttTemplate.publish(LklMqttPublishRequest.of(topic, payload).qos(qos).retained(record.isRetained()))
                    .join();
            auditRecorder.afterPublish(auditId, "BROKER_ACCEPTED", null);
            log.info("【Kafka转MQTT成功】topic={}, key={}, qos={}, payloadBytes={}",
                    topic, record.getKey(), qos, payload.length);
        } catch (Exception ex) {
            auditRecorder.afterPublish(auditId, "FAILED", ex.getClass().getSimpleName());
            log.error("【Kafka转MQTT失败】topic={}, key={}, payloadHex={}",
                    topic, record.getKey(), record.getPayloadHex(), ex);
            throw new IllegalStateException("Kafka下行命令转MQTT失败: topic=" + topic + ", key=" + record.getKey(), ex);
        }
    }
}
