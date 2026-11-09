package com.nexloko.lkl.framework.iot.bridge.config;

import com.nexloko.lkl.framework.iot.bridge.core.KafkaToMqttCommandHandler;
import com.nexloko.lkl.framework.iot.bridge.core.MqttToKafkaBridgeHandler;
import com.nexloko.lkl.framework.iot.core.LklMqttTemplate;
import com.nexloko.lkl.framework.iot.core.GatewayMqttPublishAuditRecorder;
import com.nexloko.lkl.framework.iot.kafka.config.LklMqttKafkaProperties;
import com.nexloko.lkl.framework.iot.kafka.core.MqttKafkaTemplate;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.beans.factory.ObjectProvider;

/**
 * MQTT-Kafka 桥接自动配置。
 */
@EnableConfigurationProperties({LklIotBridgeProperties.class, LklMqttKafkaProperties.class})
public class LklIotBridgeAutoConfiguration {

    @Bean
    @ConditionalOnBean(MqttKafkaTemplate.class)
    @ConditionalOnProperty(prefix = "lkl.iot.bridge", name = "mqtt-to-kafka-enabled", havingValue = "true", matchIfMissing = true)
    public MqttToKafkaBridgeHandler mqttToKafkaBridgeHandler(LklMqttKafkaProperties kafkaProperties,
                                                             MqttKafkaTemplate kafkaTemplate) {
        return new MqttToKafkaBridgeHandler(kafkaProperties, kafkaTemplate);
    }

    @Bean
    @ConditionalOnBean(LklMqttTemplate.class)
    // 下行控制默认关闭：hotel业务必须先进入 GatewayCommandService / h_self_iot_command，
    // 不能由通用Kafka桥直接绕过命令审计链路发布 thing/service。
    @ConditionalOnProperty(prefix = "lkl.iot.bridge", name = "kafka-to-mqtt-enabled", havingValue = "true", matchIfMissing = false)
    public KafkaToMqttCommandHandler kafkaToMqttCommandHandler(LklMqttKafkaProperties kafkaProperties,
                                                               LklMqttTemplate mqttTemplate,
                                                               ObjectProvider<GatewayMqttPublishAuditRecorder> auditRecorderProvider) {
        return new KafkaToMqttCommandHandler(kafkaProperties, mqttTemplate, auditRecorderProvider.getIfAvailable());
    }
}
