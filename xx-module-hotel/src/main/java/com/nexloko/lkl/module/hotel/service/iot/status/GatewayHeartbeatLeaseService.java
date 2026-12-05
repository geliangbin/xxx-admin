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


    /**
     * 抢占一次心跳 ACK 发送权。
     *
     * <p>同一 MQTT 会话内，同一 gatewayMac + logId + C1/01 只允许一个业务线程真正 publish。
     * 发布失败时由调用方释放该 Key，允许上层重试重新抢占；发布成功则保留短 TTL 抑制并发副本和 QoS 重投。</p>
     */
    public boolean tryAcquireAckGuard(String productKey, String gatewayMac, Long sessionEpoch, String logIdHex) {
        String key = buildAckGuardKey(productKey, gatewayMac, sessionEpoch, logIdHex);
        if (key == null) {
            // 作用域信息不完整时不做“猜测式”去重，避免误吞合法 ACK。
            return true;
        }
        try {
            Boolean acquired = stringRedisTemplate.opsForValue().setIfAbsent(
                    key, "1", Duration.ofSeconds(properties.effectiveAckDedupSeconds()));
            if (Boolean.FALSE.equals(acquired)) {
                log.info("[网关心跳][ACK重复抑制] key={}, ttl={}s", key, properties.effectiveAckDedupSeconds());
                return false;
            }
            if (acquired == null) {
                log.warn("[网关心跳][ACK幂等锁结果为空][降级放行] key={}", key);
            }
            return true;
        } catch (RuntimeException ex) {
            // Redis 短时异常不能阻断设备心跳 ACK：降级为允许发送，最多带来重复 ACK，不应造成设备收不到 ACK。
            log.error("[网关心跳][ACK幂等锁Redis异常][降级放行] key={}", key, ex);
            return true;
        }
    }

    /** ACK publish 失败时释放发送权，确保上层短重试仍有机会再次下发。 */
    public void releaseAckGuard(String productKey, String gatewayMac, Long sessionEpoch, String logIdHex) {
        String key = buildAckGuardKey(productKey, gatewayMac, sessionEpoch, logIdHex);
        if (key != null) {
            try {
                stringRedisTemplate.delete(key);
                log.warn("[网关心跳][ACK发送失败已释放幂等锁] key={}", key);
            } catch (RuntimeException ex) {
                log.error("[网关心跳][ACK幂等锁释放失败] key={}", key, ex);
            }
        }
    }

    public String buildAckGuardKey(String productKey, String gatewayMac, Long sessionEpoch, String logIdHex) {
        String pk = trim(productKey);
        String mac = normalizeMac(gatewayMac);
        String logId = trim(logIdHex);
        if (pk == null || mac == null || sessionEpoch == null || sessionEpoch <= 0 || logId == null) {
            return null;
        }
        return properties.effectiveAckDedupKeyPrefix()
                + pk + ":" + mac + ":" + sessionEpoch + ":" + logId.toUpperCase(Locale.ROOT) + ":C1:01";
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
