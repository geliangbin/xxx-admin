package com.nexloko.lkl.framework.iot.kafka.core;

public interface MqttKafkaRecordHandler {
    boolean supports(MqttKafkaRecord record);
    void handle(MqttKafkaRecord record) throws Exception;
}
