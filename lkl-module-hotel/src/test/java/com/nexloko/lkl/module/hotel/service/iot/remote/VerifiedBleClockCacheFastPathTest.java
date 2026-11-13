package com.nexloko.lkl.module.hotel.service.iot.remote;

import com.nexloko.lkl.framework.common.util.json.JsonUtils;
import com.nexloko.lkl.module.hotel.dal.dataobject.selfiot.SelfIotCommandDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.store.StoreDO;
import com.nexloko.lkl.module.hotel.dal.mysql.selfiot.SelfIotCommandMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.store.StoreMapper;
import com.nexloko.lkl.module.hotel.service.iot.mqtt.UplinkEventContext;
import com.nexloko.lkl.module.hotel.service.iot.status.GatewayOnlineGuardService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/** A0快速模式：只有真实B0成功匹配后缓存；A4及迟到/错误回包都不得缓存。 */
class VerifiedBleClockCacheFastPathTest {
    private static final String GATEWAY = "789F3800000D";
    private static final String LOCK = "FF27DBBB806D";
    private static final String PRODUCT = "e6cf1296";
    private static final long SEQUENCE = 448;

    private VerifiedBleClockCache cache;
    private SelfIotCommandMapper commands;
    private StoreMapper stores;
    private GatewayOnlineGuardService gatewayOnline;
    private ValueOperations<String, String> values;

    @SuppressWarnings("unchecked")
    @BeforeEach
    void setup() {
        cache = new VerifiedBleClockCache();
        commands = mock(SelfIotCommandMapper.class);
        stores = mock(StoreMapper.class);
        gatewayOnline = mock(GatewayOnlineGuardService.class);
        StringRedisTemplate redis = mock(StringRedisTemplate.class);
        values = mock(ValueOperations.class);
        when(redis.opsForValue()).thenReturn(values);
        ReflectionTestUtils.setField(cache, "redis", redis);
        ReflectionTestUtils.setField(cache, "commandMapper", commands);
        ReflectionTestUtils.setField(cache, "storeMapper", stores);
        ReflectionTestUtils.setField(cache, "onlineGuard", gatewayOnline);
        ReflectionTestUtils.setField(cache, "fastPathEnabled", true);
        ReflectionTestUtils.setField(cache, "ttlSeconds", 120L);
        ReflectionTestUtils.setField(cache, "maxClockSkewSeconds", 20L);
    }

    private SelfIotCommandDO command(LocalDateTime created) {
        SelfIotCommandDO command = new SelfIotCommandDO();
        command.setCommandNo("CMD-A0-TEST");
        command.setAction("remote_unlock_sync_clock");
        command.setStoreId(47L);
        command.setRoomId(1223L);
        command.setGatewayMac(GATEWAY);
        command.setDeviceMac(LOCK);
        command.setCreateTime(created);
        command.setExpireTime(created.plusSeconds(15));
        command.setStatus(2);
        command.setResultCode("BLE_A0_01");
        Map<String, Object> payload = new LinkedHashMap<>();
        Map<String, Object> metadata = new LinkedHashMap<>();
        metadata.put("bleSequence", SEQUENCE);
        payload.put("businessMetadata", metadata);
        payload.put("contentHex", LOCK + "A0" + "0001C0" + "00000000" + "000000" + "00");
        command.setPayloadJson(JsonUtils.toJsonString(payload));
        return command;
    }

    private UplinkEventContext reply(long utc, String sequenceHex, LocalDateTime now) {
        UplinkEventContext context = new UplinkEventContext();
        context.setLogType(0xC4);
        context.setLogSubType(0x01);
        context.setGatewayMac(GATEWAY);
        context.setProductKey(PRODUCT);
        context.setTopicGatewayMacMatched(true);
        context.setReportTime(now);
        context.setContentHex(LOCK + "B0A0" + sequenceHex + "C0016410"
                + String.format("%08X", utc) + LOCK);
        return context;
    }

    @Test
    void confirmedA0CachesProofForCurrentSession() {
        LocalDateTime now = LocalDateTime.now();
        when(commands.selectByCommandNo("CMD-A0-TEST")).thenReturn(command(now.minusSeconds(2)));
        StoreDO store = new StoreDO();
        store.setCode("1234567890AB");
        when(stores.selectByIdAndDeletedFalse(47L)).thenReturn(store);
        when(gatewayOnline.query(PRODUCT, GATEWAY)).thenReturn(
                GatewayOnlineGuardService.GatewayOnlineSnapshot.builder()
                        .online(true).gatewayMac(GATEWAY).clientId("mqtt-session")
                        .connectedAt(now.minusMinutes(1)).build());
        cache.confirmMatchedA0("CMD-A0-TEST", reply(Instant.now().getEpochSecond(), "0001C0", now));
        verify(values).set(eq("lkl:remote:a0:verified:" + GATEWAY + ":" + LOCK), anyString(), eq(Duration.ofSeconds(120)));
    }

    @Test
    void wrongSequenceDoesNotCacheProof() {
        LocalDateTime now = LocalDateTime.now();
        when(commands.selectByCommandNo("CMD-A0-TEST")).thenReturn(command(now.minusSeconds(2)));
        cache.confirmMatchedA0("CMD-A0-TEST", reply(Instant.now().getEpochSecond(), "0001C1", now));
        verifyNoInteractions(stores, gatewayOnline, values);
    }

    @Test
    void staleClockDoesNotCacheProof() {
        LocalDateTime now = LocalDateTime.now();
        when(commands.selectByCommandNo("CMD-A0-TEST")).thenReturn(command(now.minusSeconds(2)));
        cache.confirmMatchedA0("CMD-A0-TEST", reply(Instant.now().minusSeconds(120).getEpochSecond(), "0001C0", now));
        verifyNoInteractions(stores, gatewayOnline, values);
    }
}
