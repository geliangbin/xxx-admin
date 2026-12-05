package com.nexloko.lkl.framework.iot.kafka.config;

import com.nexloko.lkl.framework.iot.kafka.core.DefaultMqttKafkaTemplate;
import com.nexloko.lkl.framework.iot.kafka.core.MqttKafkaConsumerContainer;
import com.nexloko.lkl.framework.iot.kafka.core.MqttKafkaRecordHandler;
import com.nexloko.lkl.framework.iot.kafka.core.MqttKafkaTemplate;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.clients.producer.KafkaProducer;
import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.apache.kafka.common.serialization.StringSerializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;

import java.util.List;
import java.util.Properties;

/**
 * MQTT-Kafka 转发自动配置。
 */
@EnableConfigurationProperties(LklMqttKafkaProperties.class)
@ConditionalOnClass(KafkaProducer.class)
@ConditionalOnProperty(prefix = "lkl.iot.kafka", name = "enabled", havingValue = "true")
public class LklMqttKafkaAutoConfiguration {

    private static final Logger log = LoggerFactory.getLogger(LklMqttKafkaAutoConfiguration.class);

    @Bean
    @ConditionalOnMissingBean
    public KafkaProducer<String, String> lklMqttKafkaProducer(LklMqttKafkaProperties properties) {
        Properties props = new Properties();
        props.put(ProducerConfig.BOOTSTRAP_SERVERS_CONFIG, properties.getBootstrapServers());
        props.put(ProducerConfig.CLIENT_ID_CONFIG, properties.getClientId() + "-producer");
        props.put(ProducerConfig.KEY_SERIALIZER_CLASS_CONFIG, StringSerializer.class.getName());
        props.put(ProducerConfig.VALUE_SERIALIZER_CLASS_CONFIG, StringSerializer.class.getName());
        props.put(ProducerConfig.ACKS_CONFIG, properties.getProducer().getAcks());
        props.put(ProducerConfig.ENABLE_IDEMPOTENCE_CONFIG, properties.getProducer().isEnableIdempotence());
        props.put(ProducerConfig.RETRIES_CONFIG, properties.getProducer().getRetries());
        props.put(ProducerConfig.MAX_IN_FLIGHT_REQUESTS_PER_CONNECTION,
                properties.getProducer().getMaxInFlightRequestsPerConnection());
        props.put(ProducerConfig.LINGER_MS_CONFIG, properties.getProducer().getLingerMs());
        props.put(ProducerConfig.BATCH_SIZE_CONFIG, properties.getProducer().getBatchSize());
        props.put(ProducerConfig.DELIVERY_TIMEOUT_MS_CONFIG, properties.getProducer().getDeliveryTimeoutMs());
        props.put(ProducerConfig.COMPRESSION_TYPE_CONFIG, properties.getProducer().getCompressionType());
        log.info("【MQTT-Kafka生产者初始化】bootstrapServers={}, clientId={}",
                properties.getBootstrapServers(), properties.getClientId() + "-producer");
        return new KafkaProducer<>(props);
    }

    @Bean
    @ConditionalOnMissingBean
    public MqttKafkaTemplate mqttKafkaTemplate(KafkaProducer<String, String> producer) {
        return new DefaultMqttKafkaTemplate(producer);
    }

    @Bean
    @ConditionalOnMissingBean
    public KafkaConsumer<String, String> lklMqttKafkaConsumer(LklMqttKafkaProperties properties) {
        Properties props = new Properties();
        props.put(ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, properties.getBootstrapServers());
        props.put(ConsumerConfig.CLIENT_ID_CONFIG, properties.getClientId() + "-consumer");
        props.put(ConsumerConfig.GROUP_ID_CONFIG, properties.getConsumer().getGroupId());
        props.put(ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class.getName());
        props.put(ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class.getName());
        props.put(ConsumerConfig.ENABLE_AUTO_COMMIT_CONFIG, properties.getConsumer().isEnableAutoCommit());
        props.put(ConsumerConfig.MAX_POLL_RECORDS_CONFIG, properties.getConsumer().getMaxPollRecords());
        log.info("【MQTT-Kafka消费者初始化】bootstrapServers={}, groupId={}, enabled={}",
                properties.getBootstrapServers(), properties.getConsumer().getGroupId(),
                properties.getConsumer().isEnabled());
        return new KafkaConsumer<>(props);
    }

    @Bean
    public MqttKafkaConsumerContainer mqttKafkaConsumerContainer(KafkaConsumer<String, String> consumer,
                                                                 LklMqttKafkaProperties properties,
                                                                 List<MqttKafkaRecordHandler> handlers,
                                                                 MqttKafkaTemplate template) {
        return new MqttKafkaConsumerContainer(consumer, properties, handlers, template);
    }
}
