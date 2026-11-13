package com.nexloko.lkl.module.hotel.service.iot.remote;

import com.nexloko.lkl.module.hotel.service.iot.status.GatewayOnlineGuardService;
import com.nexloko.lkl.module.hotel.service.iot.command.BleRemoteCommandAckSupport;
import com.nexloko.lkl.module.hotel.service.iot.mqtt.UplinkEventContext;
import com.nexloko.lkl.module.hotel.service.iot.remote.BleLockReplyCodec;
import com.nexloko.lkl.module.hotel.dal.dataobject.selfiot.SelfIotCommandDO;
import com.nexloko.lkl.module.hotel.dal.mysql.selfiot.SelfIotCommandMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.store.StoreMapper;
import com.nexloko.lkl.module.hotel.dal.dataobject.store.StoreDO;
import java.time.Instant;
import com.nexloko.lkl.module.hotel.service.iot.status.GatewayOnlineGuardService.GatewayOnlineSnapshot;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import javax.annotation.Resource;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.util.Locale;

/**
 * A0->B0 已确认的短期时钟有效性凭据。仅用作“本次是否可省略重复 A0”优化，
 * 不参与身份、房间、设备会话与 BLE 直连状态的授权判定，更不代表 A4 开锁成功。
 * Redis 不可用/会话版本不可确认时必须回退到原有 A0+B0 流程。
 */
@Slf4j
@Component
public class VerifiedBleClockCache {
    @Resource private StringRedisTemplate redis;
    @Resource private SelfIotCommandMapper commandMapper;
    @Resource private StoreMapper storeMapper;
    @Resource private GatewayOnlineGuardService onlineGuard;
    @Value("${lkl.self-iot.remote-unlock.max-clock-skew-seconds:20}")
    private long maxClockSkewSeconds;
    @Value("${lkl.self-iot.remote-unlock.verified-clock-fast-path-enabled:true}")
    private boolean fastPathEnabled;
    @Value("${lkl.self-iot.remote-unlock.verified-clock-ttl-seconds:180}")
    private long ttlSeconds;

    private String key(String gatewayMac, String lockMac) {
        return "lkl:remote:a0:verified:" + gatewayMac.toUpperCase(Locale.ROOT)
                + ":" + lockMac.toUpperCase(Locale.ROOT);
    }

    /** 相同房间/锁、店标识和 EMQX 连接代号才允许复用，防止重连/换店/换锁后误用旧凭据。 */
    private String proof(Long storeId, Long roomId, String marker, GatewayOnlineSnapshot session) {
        if (storeId == null || roomId == null || marker == null || session == null
                || !session.isOnline() || session.getConnectedAt() == null
                || session.getClientId() == null || session.getClientId().trim().isEmpty()) return null;
        return storeId + ":" + roomId + ":" + session.getGatewayMac() + ":"
                + session.getClientId() + ":" + session.getConnectedAt() + ":" + sha256(marker);
    }

    public boolean isFresh(Long storeId, Long roomId, String gatewayMac, String lockMac,
                           String marker, GatewayOnlineSnapshot session) {
        if (!fastPathEnabled || ttlSeconds <= 0 || gatewayMac == null || lockMac == null) return false;
        String expected = proof(storeId, roomId, marker, session);
        if (expected == null) return false;
        try {
            return expected.equals(redis.opsForValue().get(key(gatewayMac, lockMac)));
        } catch (RuntimeException e) {
            log.warn("[remoteUnlock][verified A0 proof read unavailable][gatewayMac={}, lockMac={}]", gatewayMac, lockMac);
            return false;
        }
    }

    /** 只能在同一 A0 指令经网关/门锁MAC、序号、B0成功码、UTC 偏差全部校验通过后调用。 */
    public void markVerified(Long storeId, Long roomId, String gatewayMac, String lockMac,
                             String marker, GatewayOnlineSnapshot session) {
        if (!fastPathEnabled || ttlSeconds <= 0 || gatewayMac == null || lockMac == null) return;
        String value = proof(storeId, roomId, marker, session);
        if (value == null) return;
        try {
            redis.opsForValue().set(key(gatewayMac, lockMac), value,
                    Duration.ofSeconds(Math.max(1L, Math.min(300L, ttlSeconds))));
        } catch (RuntimeException e) {
            log.warn("[remoteUnlock][verified A0 proof write unavailable][gatewayMac={}, lockMac={}]", gatewayMac, lockMac);
        }
    }

    /**
     * A0快速模式的异步补证：B0 经过命令匹配并事务提交后，才可写入对时凭据。
     * 拒绝 A4、无关联 B0、失败码、时钟偏差、网关会话重建和过期消息。
     * 在独立投影线程执行，绝不阻塞 MQTT 入站事务或 A4 回执处理。
     */
    public void confirmMatchedA0(String commandNo, UplinkEventContext context) {
        if (!fastPathEnabled || commandNo == null || context == null) return;
        try {
            BleLockReplyCodec.B0 b0 = BleRemoteCommandAckSupport.extractB0(context);
            if (b0 == null || b0.getInstruction() != 0xA0 || b0.getResultCode() != 1
                    || b0.getDeviceUtcSeconds() <= 0) return;
            SelfIotCommandDO command = commandMapper.selectByCommandNo(commandNo);
            if (command == null || !"remote_unlock_sync_clock".equals(command.getAction())
                    || !Integer.valueOf(2).equals(command.getStatus())
                    || !"BLE_A0_01".equalsIgnoreCase(command.getResultCode())
                    || command.getStoreId() == null || command.getRoomId() == null
                    || !BleRemoteCommandAckSupport.matches(command, context)) return;
            long skewSeconds = Math.abs(Instant.now().getEpochSecond() - b0.getDeviceUtcSeconds());
            if (skewSeconds > Math.max(5L, maxClockSkewSeconds)) {
                log.warn("[remoteUnlock][A0_CACHE_SKIPPED_CLOCK_DRIFT][commandNo={}, skewSeconds={}]",
                        commandNo, skewSeconds);
                return;
            }
            StoreDO store = storeMapper.selectByIdAndDeletedFalse(command.getStoreId());
            if (store == null || store.getCode() == null
                    || !store.getCode().trim().matches("(?i)[0-9a-f]{12}")) return;
            GatewayOnlineSnapshot session = onlineGuard.query(context.getProductKey(), command.getGatewayMac());
            if (!session.isOnline() || session.getConnectedAt() == null || command.getCreateTime() == null
                    || session.getConnectedAt().isAfter(command.getCreateTime().plusSeconds(1))) return;
            markVerified(command.getStoreId(), command.getRoomId(), command.getGatewayMac(),
                    command.getDeviceMac(), store.getCode().trim().toUpperCase(Locale.ROOT), session);
            log.info("[remoteUnlock][A0_CLOCK_PROOF_CACHED][commandNo={}, gatewayMac={}, lockMac={}, ttlSeconds={}]",
                    commandNo, command.getGatewayMac(), command.getDeviceMac(), ttlSeconds);
        } catch (RuntimeException ex) {
            // 缓存只是性能优化；异常不得影响已完成的 B0 事务与原始日志。
            log.warn("[remoteUnlock][A0_CLOCK_PROOF_SKIPPED][commandNo={}]", commandNo, ex);
        }
    }

    /** 收到已认证的 C5 连接或断开事件时失效；避免蓝牙断连/重启后沿用旧时钟。 */
    public void invalidate(String gatewayMac, String lockMac) {
        if (gatewayMac == null || lockMac == null) return;
        try {
            redis.delete(key(gatewayMac, lockMac));
        } catch (RuntimeException e) {
            log.warn("[remoteUnlock][verified A0 proof invalidation failed][gatewayMac={}, lockMac={}]", gatewayMac, lockMac);
        }
    }

    private static String sha256(String source) {
        try {
            byte[] bytes = MessageDigest.getInstance("SHA-256").digest(source.getBytes(StandardCharsets.US_ASCII));
            StringBuilder out = new StringBuilder(64);
            for (byte b : bytes) out.append(String.format(Locale.ROOT, "%02x", b & 0xff));
            return out.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 not available", e);
        }
    }
}
