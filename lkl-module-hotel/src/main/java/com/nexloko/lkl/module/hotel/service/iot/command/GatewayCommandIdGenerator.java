package com.nexloko.lkl.module.hotel.service.iot.command;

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
        throw new IllegalStateException("无法生成不冲突的4字节MQTT commandId: gatewayMac=" + mac);
    }

    public void assertAvailable(String gatewayMac, Long commandId) {
        if (commandId == null || commandId < 0 || commandId > UINT32_MASK) {
            throw new IllegalArgumentException("commandId必须是0~4294967295的4字节无符号整数: " + commandId);
        }
        String mac = requireMac(gatewayMac);
        if (commandMapper.existsProtocolCommandId(mac, commandId)) {
            throw new IllegalArgumentException("当前网关commandId已存在，拒绝产生ACK歧义: gatewayMac="
                    + mac + ", commandId=" + commandId);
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
        if (mac == null) throw new IllegalArgumentException("gatewayMac不能为空");
        String value = mac.trim().replace(":", "").replace("-", "").replace(" ", "").toUpperCase();
        if (!value.matches("^[0-9A-F]{12}$")) {
            throw new IllegalArgumentException("gatewayMac必须为12位HEX: " + mac);
        }
        return value;
    }
}
