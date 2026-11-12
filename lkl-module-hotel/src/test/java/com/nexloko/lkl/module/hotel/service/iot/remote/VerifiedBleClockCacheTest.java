package com.nexloko.lkl.module.hotel.service.iot.remote;

import com.nexloko.lkl.module.hotel.service.iot.status.GatewayOnlineGuardService.GatewayOnlineSnapshot;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/** 避免把旧时钟凭据复用到重连/换房/换门店/断连后的真实开锁流程。 */
class VerifiedBleClockCacheTest {
    private VerifiedBleClockCache cache;
    private StringRedisTemplate redis;
    private ValueOperations<String, String> ops;
    private final Map<String, String> state = new HashMap<>();
    private static final String GW = "789F3800000D";
    private static final String LOCK = "F2BA240B4A07";
    private static final String MARKER = "AABBCCDDEEFF";

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setup() {
        cache = new VerifiedBleClockCache();
        redis = mock(StringRedisTemplate.class);
        ops = mock(ValueOperations.class);
        ReflectionTestUtils.setField(cache, "redis", redis);
        ReflectionTestUtils.setField(cache, "fastPathEnabled", true);
        ReflectionTestUtils.setField(cache, "ttlSeconds", 120L);
        when(redis.opsForValue()).thenReturn(ops);
        when(ops.get(anyString())).thenAnswer(i -> state.get(i.getArgument(0)));
        doAnswer(i -> { state.put(i.getArgument(0), i.getArgument(1)); return null; })
                .when(ops).set(anyString(), anyString(), any(Duration.class));
        when(redis.delete(anyString())).thenAnswer(i -> state.remove(i.getArgument(0)) != null);
    }

    private GatewayOnlineSnapshot session(LocalDateTime connectTime) {
        return GatewayOnlineSnapshot.builder().online(true).gatewayMac(GW)
                .clientId("device-test-gw").connectedAt(connectTime).build();
    }

    @Test
    void onlyPreviouslyConfirmedA0SessionCanTakeFastPath() {
        GatewayOnlineSnapshot s = session(LocalDateTime.of(2026, 11, 12, 10, 0));
        assertFalse(cache.isFresh(1L, 2L, GW, LOCK, MARKER, s));
        cache.markVerified(1L, 2L, GW, LOCK, MARKER, s);
        assertTrue(cache.isFresh(1L, 2L, GW, LOCK, MARKER, s));
        verify(ops).set(anyString(), anyString(), eq(Duration.ofSeconds(120)));
    }

    @Test
    void gatewayReconnectedOrStoreMarkerRotatedInvalidatesReuse() {
        GatewayOnlineSnapshot old = session(LocalDateTime.of(2026, 11, 12, 10, 0));
        cache.markVerified(1L, 2L, GW, LOCK, MARKER, old);
        assertFalse(cache.isFresh(1L, 2L, GW, LOCK, MARKER, session(LocalDateTime.of(2026, 11, 12, 10, 1))));
        assertFalse(cache.isFresh(1L, 2L, GW, LOCK, "112233445566", old));
        assertFalse(cache.isFresh(1L, 3L, GW, LOCK, MARKER, old));
    }

    @Test
    void c5DisconnectedOrReconnectedInvalidatesPositiveProof() {
        GatewayOnlineSnapshot s = session(LocalDateTime.of(2026, 11, 12, 10, 0));
        cache.markVerified(1L, 2L, GW, LOCK, MARKER, s);
        cache.invalidate(GW, LOCK);
        assertFalse(cache.isFresh(1L, 2L, GW, LOCK, MARKER, s));
    }

    @Test
    void offlineOrMissingConnectionVersionCannotReuseClock() {
        GatewayOnlineSnapshot s = session(LocalDateTime.of(2026, 11, 12, 10, 0));
        cache.markVerified(1L, 2L, GW, LOCK, MARKER, s);
        assertFalse(cache.isFresh(1L, 2L, GW, LOCK, MARKER,
                GatewayOnlineSnapshot.builder().online(false).gatewayMac(GW)
                        .connectedAt(s.getConnectedAt()).clientId(s.getClientId()).build()));
        assertFalse(cache.isFresh(1L, 2L, GW, LOCK, MARKER,
                GatewayOnlineSnapshot.builder().online(true).gatewayMac(GW)
                        .clientId(s.getClientId()).build()));
    }

    @Test
    void redisFailureMustFallBackToA0InsteadOfFailingOpen() {
        GatewayOnlineSnapshot s = session(LocalDateTime.of(2026, 11, 12, 10, 0));
        when(ops.get(anyString())).thenThrow(new IllegalStateException("redis unavailable"));
        assertFalse(cache.isFresh(1L, 2L, GW, LOCK, MARKER, s));
    }

    @Test
    void featureFlagDisablesReuseWithoutChangingOriginalUnlockPath() {
        GatewayOnlineSnapshot s = session(LocalDateTime.of(2026, 11, 12, 10, 0));
        ReflectionTestUtils.setField(cache, "fastPathEnabled", false);
        cache.markVerified(1L, 2L, GW, LOCK, MARKER, s);
        assertFalse(cache.isFresh(1L, 2L, GW, LOCK, MARKER, s));
        verify(ops, never()).set(anyString(), anyString(), any(Duration.class));
    }
}
