package com.nexloko.lkl.module.hotel.service.iot.status;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

/**
 * 网关 C1/01 定时心跳配置。
 */
@Data
@Component
@ConfigurationProperties(prefix = "hotel.self-iot.heartbeat")
public class GatewayHeartbeatProperties {

    /** 是否启用“EMQX事件 + C1/01心跳”融合在线判定。 */
    private Boolean enabled = true;

    /** 设备心跳周期，测试可配置 30/60 秒，生产建议 300 秒。 */
    private Integer intervalSeconds = 300;

    /** 连续允许丢失的心跳周期数，需求固定为 3。 */
    private Integer missThreshold = 3;

    /** 平台收到有效 C1/01 后回复给设备的固定 UTF-8 文本。 */
    private String ackPayload = "nexloko";

    /** 平台心跳 ACK 的 MQTT QoS。 */
    private Integer ackQos = 1;

    /** 等待 ACK publish 完成的最大时间。 */
    private Integer ackPublishTimeoutMillis = 3000;

    /** Redis 心跳租约 Key 前缀。 */
    private String leaseKeyPrefix = "hotel:self-iot:heartbeat:lease:";

    /** 心跳 ACK 幂等 Key 前缀；用于同一 MQTT 会话内同一 C1/01 只下发一次 ACK。 */
    private String ackDedupKeyPrefix = "hotel:self-iot:heartbeat:ack:";

    /** ACK 幂等标记保留秒数。只需覆盖 Broker 重投/并发重复消费窗口，不需要覆盖整个心跳超时时间。 */
    private Integer ackDedupSeconds = 120;

    /**
     * 当前环境预期使用的 MQTT5 shared subscription group。
     * dev/test 共用同一 EMQX 时必须不同，否则 Broker 会把同一上行消息在两个环境之间负载均衡。
     */
    private String expectedSharedGroup;

    /** shared group 与当前环境预期不一致时是否阻止应用启动。联调环境建议开启。 */
    private Boolean failOnSharedGroupMismatch = false;

    /** 启动时是否做一次 DB 超时状态补偿；用于弥补 Redis Pub/Sub 在服务停机期间不保留 expired 事件。 */
    private Boolean startupRecoveryEnabled = true;

    /** 启动补偿单批扫描上限。 */
    private Integer startupRecoveryBatchSize = 1000;

    /** 启动补偿最多批数。 */
    private Integer startupRecoveryMaxBatches = 50;

    public int effectiveIntervalSeconds() {
        return intervalSeconds == null || intervalSeconds < 5 ? 300 : intervalSeconds;
    }

    public int effectiveMissThreshold() {
        return missThreshold == null || missThreshold < 1 ? 3 : missThreshold;
    }

    public long timeoutSeconds() {
        return (long) effectiveIntervalSeconds() * effectiveMissThreshold();
    }

    public LocalDateTime deadlineFrom(LocalDateTime baseTime) {
        LocalDateTime base = baseTime == null ? LocalDateTime.now() : baseTime;
        return base.plusSeconds(timeoutSeconds());
    }

    public int effectiveAckQos() {
        int qos = ackQos == null ? 1 : ackQos;
        return Math.max(0, Math.min(qos, 2));
    }

    public int effectivePublishTimeoutMillis() {
        return ackPublishTimeoutMillis == null || ackPublishTimeoutMillis < 100 ? 3000 : ackPublishTimeoutMillis;
    }

    public String effectiveLeaseKeyPrefix() {
        return leaseKeyPrefix == null || leaseKeyPrefix.trim().isEmpty()
                ? "hotel:self-iot:heartbeat:lease:" : leaseKeyPrefix.trim();
    }

    public String effectiveAckDedupKeyPrefix() {
        return ackDedupKeyPrefix == null || ackDedupKeyPrefix.trim().isEmpty()
                ? "hotel:self-iot:heartbeat:ack:" : ackDedupKeyPrefix.trim();
    }

    public int effectiveAckDedupSeconds() {
        return ackDedupSeconds == null ? 120 : Math.max(10, Math.min(ackDedupSeconds, 3600));
    }

    public int effectiveStartupRecoveryBatchSize() {
        return startupRecoveryBatchSize == null ? 1000 : Math.max(1, Math.min(startupRecoveryBatchSize, 5000));
    }

    public int effectiveStartupRecoveryMaxBatches() {
        return startupRecoveryMaxBatches == null ? 50 : Math.max(1, Math.min(startupRecoveryMaxBatches, 200));
    }
}
