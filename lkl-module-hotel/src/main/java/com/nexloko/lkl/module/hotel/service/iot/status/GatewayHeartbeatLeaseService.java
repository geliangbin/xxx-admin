package com.nexloko.lkl.module.hotel.service.iot.status;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.Locale;

/**
 * 网关心跳 Redis 租约。
 *
 * <p>每次 EMQX connected 或有效 C1/01 到达时刷新 TTL；TTL 到期由 Redis key-expired
 * 事件驱动离线二次校验，不使用 Spring @Scheduled 全表扫描。</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class GatewayHeartbeatLeaseService {

    private final StringRedisTemplate stringRedisTemplate;
    private final GatewayHeartbeatProperties properties;

    public void refreshLease(String productKey, String gatewayMac) {
        if (!Boolean.TRUE.equals(properties.getEnabled())) {
            return;
        }
        String key = buildLeaseKey(productKey, gatewayMac);
        if (key == null) {
            return;
        }
        long timeoutSeconds = properties.timeoutSeconds();
        stringRedisTemplate.opsForValue().set(key, "1", Duration.ofSeconds(timeoutSeconds));
        log.debug("[网关心跳租约][刷新] key={}, ttl={}s", key, timeoutSeconds);
    }

    public void cancelLease(String productKey, String gatewayMac) {
        String key = buildLeaseKey(productKey, gatewayMac);
        if (key != null) {
            stringRedisTemplate.delete(key);
            log.debug("[网关心跳租约][取消] key={}", key);
        }
    }

    public String buildLeaseKey(String productKey, String gatewayMac) {
        String pk = trim(productKey);
        String mac = normalizeMac(gatewayMac);
        if (pk == null || mac == null) {
            return null;
        }
        return properties.effectiveLeaseKeyPrefix() + pk + ":" + mac;
    }

    public LeaseIdentity parseExpiredLeaseKey(String key) {
        String prefix = properties.effectiveLeaseKeyPrefix();
        if (key == null || !key.startsWith(prefix)) {
            return null;
        }
        String remain = key.substring(prefix.length());
        int split = remain.lastIndexOf(':');
        if (split <= 0 || split >= remain.length() - 1) {
            return null;
        }
        String productKey = trim(remain.substring(0, split));
        String mac = normalizeMac(remain.substring(split + 1));
        return productKey == null || mac == null ? null : new LeaseIdentity(productKey, mac);
    }

    private String trim(String value) {
        return value == null || value.trim().isEmpty() ? null : value.trim();
    }

    private String normalizeMac(String value) {
        String text = trim(value);
        if (text == null) return null;
        String mac = text.replace(":", "").replace("-", "").replace(" ", "").toUpperCase(Locale.ROOT);
        return mac.matches("^[0-9A-F]{12}$") ? mac : null;
    }

    public record LeaseIdentity(String productKey, String gatewayMac) {}
}
