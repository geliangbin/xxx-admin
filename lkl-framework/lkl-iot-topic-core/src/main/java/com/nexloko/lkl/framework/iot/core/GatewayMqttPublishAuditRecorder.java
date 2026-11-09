package com.nexloko.lkl.framework.iot.core;

/**
 * Optional audit hook for MQTT publishes that bypass the hotel command dispatcher
 * (for example, the Kafka-to-MQTT bridge). Implementations must persist the audit
 * fact before the actual MQTT publish so an unlogged command is never sent.
 */
public interface GatewayMqttPublishAuditRecorder {

    String beforePublish(String topic, byte[] payload, int qos, boolean retained,
                         String sourceChannel, String sourceReference, java.util.Map<String, String> metadata);

    void afterPublish(String ingestId, String publishStatus, String errorCode);
}
