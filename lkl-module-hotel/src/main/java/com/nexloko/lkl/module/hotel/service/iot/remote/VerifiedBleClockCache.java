package com.nexloko.lkl.module.hotel.service.iot.remote;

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
    @Value("${lkl.self-iot.remote-unlock.verified-clock-fast-path-enabled:true}")
    private boolean fastPathEnabled;
    @Value("${lkl.self-iot.remote-unlock.verified-clock-ttl-seconds:120}")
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
