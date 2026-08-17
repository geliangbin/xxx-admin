package com.nexloko.lkl.framework.iot.kafka.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.ArrayList;
import java.util.List;

/**
 * MQTT-Kafka 转发组件配置。
 */
@ConfigurationProperties(prefix = "lkl.iot.kafka")
public class LklMqttKafkaProperties {

    /** 是否启用 Kafka 组件；未部署 Kafka 时保持 false，避免启动后持续报错。 */
    private boolean enabled = false;
    private String bootstrapServers = "127.0.0.1:9092";
    private String clientId = "lkl-admin-iot";
    private Producer producer = new Producer();
    private Consumer consumer = new Consumer();
    private Topics topics = new Topics();

    public static class Producer {
        private String acks = "all";
        private boolean enableIdempotence = true;
        private int retries = Integer.MAX_VALUE;
        private int maxInFlightRequestsPerConnection = 5;
        private int lingerMs = 5;
        private int batchSize = 32768;
        private int deliveryTimeoutMs = 120000;
        private String compressionType = "zstd";

        public String getAcks() {
            return acks;
        }

        public void setAcks(String acks) {
            this.acks = acks;
        }

        public boolean isEnableIdempotence() {
            return enableIdempotence;
        }

        public void setEnableIdempotence(boolean enableIdempotence) {
            this.enableIdempotence = enableIdempotence;
        }

        public int getRetries() {
            return retries;
        }

        public void setRetries(int retries) {
            this.retries = retries;
        }

        public int getMaxInFlightRequestsPerConnection() {
            return maxInFlightRequestsPerConnection;
        }

        public void setMaxInFlightRequestsPerConnection(int maxInFlightRequestsPerConnection) {
            this.maxInFlightRequestsPerConnection = maxInFlightRequestsPerConnection;
        }

        public int getLingerMs() {
            return lingerMs;
        }

        public void setLingerMs(int lingerMs) {
            this.lingerMs = lingerMs;
        }

        public int getBatchSize() {
            return batchSize;
        }

        public void setBatchSize(int batchSize) {
            this.batchSize = batchSize;
        }

        public int getDeliveryTimeoutMs() {
            return deliveryTimeoutMs;
        }

        public void setDeliveryTimeoutMs(int deliveryTimeoutMs) {
            this.deliveryTimeoutMs = deliveryTimeoutMs;
        }

        public String getCompressionType() {
            return compressionType;
        }

        public void setCompressionType(String compressionType) {
            this.compressionType = compressionType;
        }
    }

    public static class Consumer {
        private boolean enabled = false;
        private String groupId = "lkl-admin-iot-command";
        private boolean enableAutoCommit = false;
        private int pollTimeoutMs = 1000;
        private int maxPollRecords = 200;
        private List<String> subscribeTopics = new ArrayList<>();

        public boolean isEnabled() {
            return enabled;
        }

        public void setEnabled(boolean enabled) {
            this.enabled = enabled;
        }

        public String getGroupId() {
            return groupId;
        }

        public void setGroupId(String groupId) {
            this.groupId = groupId;
        }

        public boolean isEnableAutoCommit() {
            return enableAutoCommit;
        }

        public void setEnableAutoCommit(boolean enableAutoCommit) {
            this.enableAutoCommit = enableAutoCommit;
        }

        public int getPollTimeoutMs() {
            return pollTimeoutMs;
        }

        public void setPollTimeoutMs(int pollTimeoutMs) {
            this.pollTimeoutMs = pollTimeoutMs;
        }

        public int getMaxPollRecords() {
            return maxPollRecords;
        }

        public void setMaxPollRecords(int maxPollRecords) {
            this.maxPollRecords = maxPollRecords;
        }

        public List<String> getSubscribeTopics() {
            return subscribeTopics;
        }

        public void setSubscribeTopics(List<String> subscribeTopics) {
            this.subscribeTopics = subscribeTopics;
        }
    }

    public static class Topics {
        /** MQTT上行消息统一落入该Kafka Topic。 */
        private String up = "iot.mqtt.up";
        /** 后台命令统一从该Kafka Topic消费，然后转发到 MQTT service Topic。 */
        private String commandDown = "iot.mqtt.command.down";
        private String status = "iot.mqtt.status";
        private String deadLetter = "iot.mqtt.dlt";

        public String getUp() {
            return up;
        }

        public void setUp(String up) {
            this.up = up;
        }

        public String getCommandDown() {
            return commandDown;
        }

        public void setCommandDown(String commandDown) {
            this.commandDown = commandDown;
        }

        public String getStatus() {
            return status;
        }

        public void setStatus(String status) {
            this.status = status;
        }

        public String getDeadLetter() {
            return deadLetter;
        }

        public void setDeadLetter(String deadLetter) {
            this.deadLetter = deadLetter;
        }
    }

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public String getBootstrapServers() {
        return bootstrapServers;
    }

    public void setBootstrapServers(String bootstrapServers) {
        this.bootstrapServers = bootstrapServers;
    }

    public String getClientId() {
        return clientId;
    }

    public void setClientId(String clientId) {
        this.clientId = clientId;
    }

    public Producer getProducer() {
        return producer;
    }

    public void setProducer(Producer producer) {
        this.producer = producer;
    }

    public Consumer getConsumer() {
        return consumer;
    }

    public void setConsumer(Consumer consumer) {
        this.consumer = consumer;
    }

    public Topics getTopics() {
        return topics;
    }

    public void setTopics(Topics topics) {
        this.topics = topics;
    }
}
