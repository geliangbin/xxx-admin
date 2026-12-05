package com.nexloko.lkl.framework.iot.bridge.core;

import com.nexloko.lkl.framework.iot.core.LklMqttMessage;
import com.nexloko.lkl.framework.iot.core.LklMqttMessageHandler;
import com.nexloko.lkl.framework.iot.core.LklMqttTopicInfo;
import com.nexloko.lkl.framework.iot.kafka.config.LklMqttKafkaProperties;
import com.nexloko.lkl.framework.iot.kafka.core.MqttKafkaRecord;
import com.nexloko.lkl.framework.iot.kafka.core.MqttKafkaTemplate;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * MQTT 上行消息转 Kafka。
 *
 * <p>只处理业务上行 Topic：sys/{productKey}/{gatewayMac}/thing/event。</p>
 */
public class MqttToKafkaBridgeHandler implements LklMqttMessageHandler {

    private static final Logger log = LoggerFactory.getLogger(MqttToKafkaBridgeHandler.class);

    private final LklMqttKafkaProperties kafkaProperties;
    private final MqttKafkaTemplate kafkaTemplate;

    public MqttToKafkaBridgeHandler(LklMqttKafkaProperties kafkaProperties, MqttKafkaTemplate kafkaTemplate) {
        this.kafkaProperties = kafkaProperties;
        this.kafkaTemplate = kafkaTemplate;
    }

    @Override
    public boolean supports(LklMqttMessage message) {
        return message != null && message.getTopicInfo() != null && message.getTopicInfo().isEvent();
    }

    @Override
    public void handle(LklMqttMessage message) {
        LklMqttTopicInfo info = message.getTopicInfo();
        MqttKafkaRecord record = new MqttKafkaRecord();
        record.setKafkaTopic(kafkaProperties.getTopics().getUp());
        record.setKey(info.getDeviceMac());
        record.setMqttTopic(message.getTopic());
        record.setProductKey(info.getProductKey());
        record.setDeviceMac(info.getDeviceMac());
        record.setThingPath(info.getThingPath());
        record.setPayloadHex(message.getPayloadAsHex());
        record.setMqttQos(message.getQos());
        record.setRetained(message.isRetained());
        record.getHeaders().put("mqttProtocol", message.getProtocolVersion().name());
        record.getHeaders().put("productKey", info.getProductKey());
        record.getHeaders().put("deviceMac", info.getDeviceMac());

        kafkaTemplate.send(record)
                .thenRun(() -> log.info("【MQTT转Kafka成功】mqttTopic={}, kafkaTopic={}, deviceMac={}, payloadBytes={}",
                        message.getTopic(), record.getKafkaTopic(), info.getDeviceMac(), message.getPayloadLength()))
                .exceptionally(ex -> {
                    log.error("【MQTT转Kafka失败】mqttTopic={}, kafkaTopic={}, deviceMac={}",
                            message.getTopic(), record.getKafkaTopic(), info.getDeviceMac(), ex);
                    return null;
                });
    }
}
