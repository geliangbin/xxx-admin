package com.nexloko.lkl.framework.iot.bridge.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * MQTT 与 Kafka 双向桥接配置。
 */
@ConfigurationProperties(prefix = "lkl.iot.bridge")
public class LklIotBridgeProperties {

    /** MQTT 上行 event -> Kafka。 */
    private boolean mqttToKafkaEnabled = true;

    /** Kafka 下行命令 -> MQTT service。 */
    private boolean kafkaToMqttEnabled = true;

    public boolean isMqttToKafkaEnabled() {
        return mqttToKafkaEnabled;
    }

    public void setMqttToKafkaEnabled(boolean mqttToKafkaEnabled) {
        this.mqttToKafkaEnabled = mqttToKafkaEnabled;
    }

    public boolean isKafkaToMqttEnabled() {
        return kafkaToMqttEnabled;
    }

    public void setKafkaToMqttEnabled(boolean kafkaToMqttEnabled) {
        this.kafkaToMqttEnabled = kafkaToMqttEnabled;
    }
}
