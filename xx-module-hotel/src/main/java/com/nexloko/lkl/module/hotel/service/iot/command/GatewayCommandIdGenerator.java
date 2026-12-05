package com.nexloko.lkl.module.hotel.service.iot.command;

import static com.nexloko.lkl.framework.common.exception.util.ServiceExceptionUtil.exception;

import static com.nexloko.lkl.module.hotel.enums.HotelExceptionErrorCodeConstants.*;

import com.nexloko.lkl.framework.iot.core.protocol.LklGatewayMqttFrameCodec;
import com.nexloko.lkl.module.hotel.dal.mysql.selfiot.SelfIotCommandMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import javax.annotation.Resource;

/**
 * 4 字节 MQTT commandId 生成器。
 *
 * <p>优先使用 Redis INCR 保证多实例并发下的单调序列；Redis 不可用时退化到核心层
 * 随机起点单调序列。最终仍通过 h_self_iot_command(gateway_mac, protocol_command_id)
 * 唯一键/查询做防碰撞。</p>
 */
@Slf4j
@Component
public class GatewayCommandIdGenerator {

    private static final long UINT32_MASK = 0xFFFF_FFFFL;
    private static final int MAX_ATTEMPTS = 32;
    private static final String REDIS_PREFIX = "lkl:iot:mqtt:command-id:";

    @Resource
    private StringRedisTemplate stringRedisTemplate;
    @Resource
    private SelfIotCommandMapper commandMapper;

    public long next(String gatewayMac) {
        String mac = requireMac(gatewayMac);
        for (int attempt = 0; attempt < MAX_ATTEMPTS; attempt++) {
            long candidate = nextCandidate(mac);
            if (candidate == 0L) {
                continue;
            }
            if (!commandMapper.existsProtocolCommandId(mac, candidate)) {
                return candidate;
            }
        }
        throw exception(HOTEL_GATEWAY_COMMAND_ID_GENERATOR_248, mac);
    }

    public void assertAvailable(String gatewayMac, Long commandId) {
        if (commandId == null || commandId < 0 || commandId > UINT32_MASK) {
            throw exception(HOTEL_GATEWAY_COMMAND_ID_GENERATOR_249, commandId);
        }
        String mac = requireMac(gatewayMac);
        if (commandMapper.existsProtocolCommandId(mac, commandId)) {
            throw exception(HOTEL_GATEWAY_COMMAND_ID_GENERATOR_250, mac, commandId);
        }
    }

    private long nextCandidate(String gatewayMac) {
        try {
            Long value = stringRedisTemplate.opsForValue().increment(REDIS_PREFIX + gatewayMac);
            if (value != null) {
                return value & UINT32_MASK;
            }
        } catch (Exception ex) {
            log.warn("[GatewayCommandIdGenerator][Redis不可用，使用本机序列兜底][gatewayMac={}]", gatewayMac, ex);
        }
        return LklGatewayMqttFrameCodec.currentCommandId();
    }

    private String requireMac(String mac) {
        if (mac == null) throw exception(HOTEL_GATEWAY_COMMAND_ID_GENERATOR_251);
        String value = mac.trim().replace(":", "").replace("-", "").replace(" ", "").toUpperCase();
        if (!value.matches("^[0-9A-F]{12}$")) {
            throw exception(HOTEL_GATEWAY_COMMAND_ID_GENERATOR_252, mac);
        }
        return value;
    }
}
