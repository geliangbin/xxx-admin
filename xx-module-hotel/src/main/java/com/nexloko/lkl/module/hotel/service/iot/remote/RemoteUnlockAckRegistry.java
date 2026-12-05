package com.nexloko.lkl.module.hotel.service.iot.remote;

import static com.nexloko.lkl.framework.common.exception.util.ServiceExceptionUtil.exception;

import static com.nexloko.lkl.module.hotel.enums.HotelExceptionErrorCodeConstants.*;

import com.nexloko.lkl.module.hotel.service.iot.mqtt.UplinkEventContext;
import com.nexloko.lkl.module.hotel.service.iot.command.BleRemoteCommandAckSupport;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 本实例内的 A0 B0 回执即时唤醒通道，避免每 250ms 全表扫描 C4/01。
 * 不能作为最终可靠性依据：共享订阅在其它实例消费时，以 DB 命令终态作为兜底。
 * 仅由已经通过身份、MAC/序号/时间窗校验并提交数据库的回执唤醒。
 */
@Component
public class RemoteUnlockAckRegistry {
    private final ConcurrentHashMap<String, CompletableFuture<Ack>> waiting = new ConcurrentHashMap<>();

    public static final class Ack {
        private final String commandNo;
        private final BleLockReplyCodec.B0 b0;
        private final LocalDateTime receivedAt;
        private Ack(String commandNo, BleLockReplyCodec.B0 b0, LocalDateTime receivedAt) {
            this.commandNo = commandNo;
            this.b0 = b0;
            this.receivedAt = receivedAt;
        }
        public String getCommandNo() { return commandNo; }
        public BleLockReplyCodec.B0 getB0() { return b0; }
        public LocalDateTime getReceivedAt() { return receivedAt; }
    }

    private String key(String gatewayMac, String lockMac, int instruction, long sequence) {
        return gatewayMac.toUpperCase(Locale.ROOT) + ':' + lockMac.toUpperCase(Locale.ROOT)
                + ':' + instruction + ':' + sequence;
    }

    public CompletableFuture<Ack> register(String gatewayMac, String lockMac, int instruction, long sequence) {
        String key = key(gatewayMac, lockMac, instruction, sequence);
        CompletableFuture<Ack> future = new CompletableFuture<>();
        if (waiting.putIfAbsent(key, future) != null) {
            throw exception(HOTEL_REMOTE_UNLOCK_ACK_REGISTRY_212);
        }
        return future;
    }

    public void unregister(String gatewayMac, String lockMac, int instruction, long sequence,
                           CompletableFuture<Ack> future) {
        waiting.remove(key(gatewayMac, lockMac, instruction, sequence), future);
    }

    public void confirmAfterCommit(String commandNo, UplinkEventContext context) {
        if (commandNo == null || context == null || !Boolean.TRUE.equals(context.getTopicGatewayMacMatched())) return;
        BleLockReplyCodec.B0 b0 = BleRemoteCommandAckSupport.extractB0(context);
        if (b0 == null || b0.getInstruction() != 0xA0) return;
        String hex = context.getContentHex();
        if (hex == null || hex.length() != 50 || context.getGatewayMac() == null) return;
        String key = key(context.getGatewayMac(), hex.substring(0, 12), b0.getInstruction(), b0.getSequence());
        CompletableFuture<Ack> future = waiting.get(key);
        if (future == null) return;
        LocalDateTime receivedAt = context.getReportTime();
        if (context.getMqttReceivedAt() != null) {
            try {
                receivedAt = Instant.parse(context.getMqttReceivedAt())
                        .atZone(ZoneId.of("Asia/Shanghai")).toLocalDateTime();
            } catch (RuntimeException ignored) { /* reportTime already comes from backend receive clock */ }
        }
        future.complete(new Ack(commandNo, b0, receivedAt));
    }

    /** 跨实例订阅兜底：从数据库里已提交的同一条命令回执恢复完整B0及接收时间。 */
    @SuppressWarnings("unchecked")
    public Ack fromPersistedCommand(String commandNo, String resultJson, String lockMac) {
        if (resultJson == null) return null;
        try {
            java.util.Map<String, Object> data = com.nexloko.lkl.framework.common.util.json.JsonUtils
                    .parseObject(resultJson, java.util.Map.class);
            if (data == null) return null;
            BleLockReplyCodec.B0 b0 = BleLockReplyCodec.decodeB0((String) data.get("contentHex"), lockMac);
            if (b0 == null || b0.getInstruction() != 0xA0) return null;
            LocalDateTime at;
            Object receivedMillis = data.get("receiveTime");
            if (receivedMillis instanceof Number) {
                at = Instant.ofEpochMilli(((Number) receivedMillis).longValue())
                        .atZone(ZoneId.of("Asia/Shanghai")).toLocalDateTime();
            } else {
                at = Instant.parse((String) data.get("mqttReceivedAt"))
                        .atZone(ZoneId.of("Asia/Shanghai")).toLocalDateTime();
            }
            return new Ack(commandNo, b0, at);
        } catch (RuntimeException ex) {
            return null;
        }
    }
}
